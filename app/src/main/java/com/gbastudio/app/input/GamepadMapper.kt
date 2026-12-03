package com.gbastudio.app.input

import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import kotlin.math.abs

/**
 * Libretro Joypad 位掩码常量（与 libretro.h 严格对齐）。
 */
object RetroButton {
    const val B = 1 shl 0
    const val Y = 1 shl 1
    const val SELECT = 1 shl 2
    const val START = 1 shl 3
    const val UP = 1 shl 4
    const val DOWN = 1 shl 5
    const val LEFT = 1 shl 6
    const val RIGHT = 1 shl 7
    const val A = 1 shl 8
    const val X = 1 shl 9
    const val L = 1 shl 10
    const val R = 1 shl 11
    const val L2 = 1 shl 12
    const val R2 = 1 shl 13
    const val L3 = 1 shl 14
    const val R3 = 1 shl 15

    fun isGamepadSource(event: KeyEvent): Boolean {
        val src = event.source
        return (src and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD ||
            (src and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK ||
            (src and InputDevice.SOURCE_DPAD) == InputDevice.SOURCE_DPAD
    }

    fun isJoystickMotion(event: MotionEvent): Boolean {
        return (event.source and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK ||
            (event.source and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD
    }
}

/**
 * 将安卓实体掌机手柄 KeyEvent 与 MotionEvent (HAT/LeftStick/L2/R2/LC/RC) 统一映射为标准按键状态集合。
 */
class GamepadMapper(var swapAB: Boolean = false) {
    private val keyButtons = HashSet<Int>()
    private val axisButtons = HashSet<Int>()
    private val extraTokens = HashSet<String>()

    var boundExtraTokens: Set<String> = emptySet()

    var touchMask: Int = 0

    var onPhysicalGamepadActive: (() -> Unit)? = null

    companion object {
        private val SYSTEM_RESERVED_KEYS = setOf(
            KeyEvent.KEYCODE_VOLUME_UP,
            KeyEvent.KEYCODE_VOLUME_DOWN,
            KeyEvent.KEYCODE_VOLUME_MUTE,
            KeyEvent.KEYCODE_POWER,
            KeyEvent.KEYCODE_HOME,
            KeyEvent.KEYCODE_APP_SWITCH,
            KeyEvent.KEYCODE_BACK
        )

        fun mapSpecialHotkeyToken(keyCode: Int): String? {
            return when (keyCode) {
                KeyEvent.KEYCODE_BUTTON_C, KeyEvent.KEYCODE_BUTTON_1, KeyEvent.KEYCODE_F1 -> "LC"
                KeyEvent.KEYCODE_BUTTON_Z, KeyEvent.KEYCODE_BUTTON_2, KeyEvent.KEYCODE_F2 -> "RC"
                else -> null
            }
        }

        fun keyEventToCaptureToken(keyCode: Int, swapAB: Boolean): String? {
            if (keyCode in SYSTEM_RESERVED_KEYS) return null
            mapSpecialHotkeyToken(keyCode)?.let { return it }
            val mapper = GamepadMapper(swapAB)
            mapper.keyCodeToToken(keyCode)?.let { return it }
            return "KEY_$keyCode"
        }

        fun formatTokenDisplay(token: String): String {
            return when {
                token == "LC" -> "LC (左功能键)"
                token == "RC" -> "RC (右功能键)"
                token.startsWith("KEY_") -> {
                    val code = token.removePrefix("KEY_").toIntOrNull()
                    if (code != null) KeyEvent.keyCodeToString(code).removePrefix("KEYCODE_") else token
                }
                else -> token
            }
        }
    }

    fun currentAllPressedTokens(): Set<String> {
        val out = HashSet<String>()
        val combined = currentLibretroMask()
        if ((combined and RetroButton.SELECT) != 0) out.add("SELECT")
        if ((combined and RetroButton.START) != 0) out.add("START")
        if ((combined and RetroButton.A) != 0) out.add("A")
        if ((combined and RetroButton.B) != 0) out.add("B")
        if ((combined and RetroButton.X) != 0) out.add("X")
        if ((combined and RetroButton.Y) != 0) out.add("Y")
        if ((combined and RetroButton.L) != 0) out.add("L1")
        if ((combined and RetroButton.R) != 0) out.add("R1")
        if ((combined and RetroButton.L2) != 0) out.add("L2")
        if ((combined and RetroButton.R2) != 0) out.add("R2")
        if ((combined and RetroButton.L3) != 0) out.add("L3")
        if ((combined and RetroButton.R3) != 0) out.add("R3")
        if ((combined and RetroButton.UP) != 0) out.add("UP")
        if ((combined and RetroButton.DOWN) != 0) out.add("DOWN")
        if ((combined and RetroButton.LEFT) != 0) out.add("LEFT")
        if ((combined and RetroButton.RIGHT) != 0) out.add("RIGHT")
        out.addAll(extraTokens)
        return out
    }

    fun currentLibretroMask(): Int {
        var mask = touchMask
        for (bit in keyButtons) mask = mask or bit
        for (bit in axisButtons) mask = mask or bit
        return mask
    }

    fun mapKeyCodeToBit(keyCode: Int): Int? {
        return when (keyCode) {
            KeyEvent.KEYCODE_BUTTON_A -> if (swapAB) RetroButton.B else RetroButton.A
            KeyEvent.KEYCODE_BUTTON_B -> if (swapAB) RetroButton.A else RetroButton.B
            KeyEvent.KEYCODE_BUTTON_X -> RetroButton.X
            KeyEvent.KEYCODE_BUTTON_Y -> RetroButton.Y
            KeyEvent.KEYCODE_BUTTON_L1 -> RetroButton.L
            KeyEvent.KEYCODE_BUTTON_R1 -> RetroButton.R
            KeyEvent.KEYCODE_BUTTON_L2 -> RetroButton.L2
            KeyEvent.KEYCODE_BUTTON_R2 -> RetroButton.R2
            KeyEvent.KEYCODE_BUTTON_THUMBL -> RetroButton.L3
            KeyEvent.KEYCODE_BUTTON_THUMBR -> RetroButton.R3
            KeyEvent.KEYCODE_BUTTON_SELECT -> RetroButton.SELECT
            KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_MENU -> RetroButton.START
            KeyEvent.KEYCODE_DPAD_UP -> RetroButton.UP
            KeyEvent.KEYCODE_DPAD_DOWN -> RetroButton.DOWN
            KeyEvent.KEYCODE_DPAD_LEFT -> RetroButton.LEFT
            KeyEvent.KEYCODE_DPAD_RIGHT -> RetroButton.RIGHT
            // Keyboard testing support
            KeyEvent.KEYCODE_Z -> RetroButton.A
            KeyEvent.KEYCODE_X -> RetroButton.B
            KeyEvent.KEYCODE_Q -> RetroButton.L
            KeyEvent.KEYCODE_W -> RetroButton.R
            KeyEvent.KEYCODE_ENTER -> RetroButton.START
            KeyEvent.KEYCODE_SHIFT_RIGHT, KeyEvent.KEYCODE_SPACE -> RetroButton.SELECT
            else -> null
        }
    }

    fun keyCodeToToken(keyCode: Int): String? {
        mapSpecialHotkeyToken(keyCode)?.let { return it }
        return when (mapKeyCodeToBit(keyCode)) {
            RetroButton.A -> "A"
            RetroButton.B -> "B"
            RetroButton.X -> "X"
            RetroButton.Y -> "Y"
            RetroButton.L -> "L1"
            RetroButton.R -> "R1"
            RetroButton.L2 -> "L2"
            RetroButton.R2 -> "R2"
            RetroButton.L3 -> "L3"
            RetroButton.R3 -> "R3"
            RetroButton.SELECT -> "SELECT"
            RetroButton.START -> "START"
            RetroButton.UP -> "UP"
            RetroButton.DOWN -> "DOWN"
            RetroButton.LEFT -> "LEFT"
            RetroButton.RIGHT -> "RIGHT"
            else -> null
        }
    }

    fun handleKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (keyCode in SYSTEM_RESERVED_KEYS) return false
        val bit = mapKeyCodeToBit(keyCode)
        if (bit != null) {
            if (RetroButton.isGamepadSource(event)) {
                onPhysicalGamepadActive?.invoke()
            }
            keyButtons.add(bit)
            return true
        }
        val special = mapSpecialHotkeyToken(keyCode)
        val rawTok = "KEY_$keyCode"
        if (special != null || rawTok in boundExtraTokens || RetroButton.isGamepadSource(event)) {
            onPhysicalGamepadActive?.invoke()
            extraTokens.add(special ?: rawTok)
            return true
        }
        return false
    }

    fun handleKeyUp(keyCode: Int): Boolean {
        if (keyCode in SYSTEM_RESERVED_KEYS) return false
        val bit = mapKeyCodeToBit(keyCode)
        if (bit != null) {
            keyButtons.remove(bit)
            return true
        }
        val special = mapSpecialHotkeyToken(keyCode)
        val rawTok = "KEY_$keyCode"
        val removedSpecial = if (special != null) extraTokens.remove(special) else false
        val removedRaw = extraTokens.remove(rawTok)
        return removedSpecial || removedRaw
    }

    fun handleMotionEvent(event: MotionEvent): Boolean {
        if (!RetroButton.isJoystickMotion(event)) return false
        axisButtons.clear()

        val hatX = event.getAxisValue(MotionEvent.AXIS_HAT_X)
        val hatY = event.getAxisValue(MotionEvent.AXIS_HAT_Y)
        val stickX = event.getAxisValue(MotionEvent.AXIS_X)
        val stickY = event.getAxisValue(MotionEvent.AXIS_Y)

        if (hatX < -0.5f || stickX < -0.55f) axisButtons.add(RetroButton.LEFT)
        if (hatX > 0.5f || stickX > 0.55f) axisButtons.add(RetroButton.RIGHT)
        if (hatY < -0.5f || stickY < -0.55f) axisButtons.add(RetroButton.UP)
        if (hatY > 0.5f || stickY > 0.55f) axisButtons.add(RetroButton.DOWN)

        val l2 = maxOf(
            event.getAxisValue(MotionEvent.AXIS_LTRIGGER),
            event.getAxisValue(MotionEvent.AXIS_BRAKE)
        )
        val r2 = maxOf(
            event.getAxisValue(MotionEvent.AXIS_RTRIGGER),
            event.getAxisValue(MotionEvent.AXIS_GAS)
        )
        if (l2 > 0.45f) axisButtons.add(RetroButton.L2)
        if (r2 > 0.45f) axisButtons.add(RetroButton.R2)

        if (abs(hatX) > 0.3f || abs(hatY) > 0.3f || abs(stickX) > 0.3f || abs(stickY) > 0.3f || l2 > 0.3f || r2 > 0.3f) {
            onPhysicalGamepadActive?.invoke()
        }
        return true
    }

    fun reset() {
        keyButtons.clear()
        axisButtons.clear()
        extraTokens.clear()
        touchMask = 0
    }
}
