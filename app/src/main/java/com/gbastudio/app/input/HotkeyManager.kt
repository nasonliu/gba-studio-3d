package com.gbastudio.app.input

enum class HotkeyAction(
    val key: String,
    val label: String,
    val defaultTrigger: String,
    val isHoldAction: Boolean = false
) {
    QUICK_SAVE("quick_save", "即时存档", "R1"),
    QUICK_LOAD("quick_load", "即时读档", "L1"),
    SLOT_NEXT("slot_next", "下一个存档槽", "RIGHT"),
    SLOT_PREV("slot_prev", "上一个存档槽", "LEFT"),
    FAST_FORWARD("fast_forward", "按住快进 (3×)", "R2", isHoldAction = true),
    REWIND("rewind", "按住倒带 (时光倒流)", "L2", isHoldAction = true),
    NEXT_SHADER("next_shader", "切换下一个滤镜", "DOWN"),
    PREV_SHADER("prev_shader", "切换上一个滤镜", "UP"),
    NEXT_BEZEL("next_bezel", "切换边框遮罩", "Y"),
    QUICK_MENU("quick_menu", "打开快捷菜单", "X")
}

data class HotkeyEvaluation(
    val triggeredOneShot: List<HotkeyAction>,
    val activeHoldActions: Set<HotkeyAction>,
    val blockGameInput: Boolean
)

/**
 * 免误触掌机组合热键 + KPA 单键直达热键状态机：
 * 1. 按住修饰键（默认 SELECT）配合触发键时激活组合热键并屏蔽对 GBA 本体的按键渗透。
 * 2. 开启 directHotkeysEnabled（攻氪 Pocket Advance 默认开启）时，L2/R2/LC/RC 可单键直达快进/倒带/存档/菜单，
 *    且在游戏过程中不阻塞十字键与 A/B 操控。
 */
class HotkeyManager(
    var modifierToken: String = "SELECT",
    bindings: Map<HotkeyAction, String> = emptyMap(),
    var directHotkeysEnabled: Boolean = false,
    directBindings: Map<HotkeyAction, String> = defaultKpaDirectBindings()
) {
    companion object {
        fun defaultKpaDirectBindings(): Map<HotkeyAction, String> = mapOf(
            HotkeyAction.FAST_FORWARD to "R2",
            HotkeyAction.REWIND to "L2",
            HotkeyAction.QUICK_SAVE to "LC",
            HotkeyAction.QUICK_MENU to "RC"
        )
    }

    private val actionBindings = HotkeyAction.entries.associateWith {
        bindings[it] ?: it.defaultTrigger
    }.toMutableMap()

    private val directActionBindings = directBindings.toMutableMap()

    private val latchedOneShot = HashSet<HotkeyAction>()
    private val latchedDirectOneShot = HashSet<HotkeyAction>()

    fun setBinding(action: HotkeyAction, triggerToken: String) {
        actionBindings[action] = triggerToken
    }

    fun getBinding(action: HotkeyAction): String = actionBindings[action] ?: action.defaultTrigger

    fun setDirectBinding(action: HotkeyAction, triggerToken: String?) {
        if (triggerToken.isNullOrBlank()) {
            directActionBindings.remove(action)
        } else {
            directActionBindings[action] = triggerToken
        }
    }

    fun getDirectBinding(action: HotkeyAction): String? = directActionBindings[action]

    fun evaluate(pressedTokens: Set<String>): HotkeyEvaluation {
        val triggered = mutableListOf<HotkeyAction>()
        val activeHold = mutableSetOf<HotkeyAction>()
        val modHeld = pressedTokens.contains(modifierToken)

        if (modHeld) {
            latchedDirectOneShot.clear()
            for (action in HotkeyAction.entries) {
                val trigger = actionBindings[action] ?: continue
                val isPressed = pressedTokens.contains(trigger)
                if (action.isHoldAction) {
                    if (isPressed) activeHold.add(action)
                } else {
                    if (isPressed) {
                        if (!latchedOneShot.contains(action)) {
                            latchedOneShot.add(action)
                            triggered.add(action)
                        }
                    } else {
                        latchedOneShot.remove(action)
                    }
                }
            }
            val suppress = activeHold.isNotEmpty() || triggered.isNotEmpty() || latchedOneShot.isNotEmpty()
            return HotkeyEvaluation(
                triggeredOneShot = triggered,
                activeHoldActions = activeHold,
                blockGameInput = suppress
            )
        }

        latchedOneShot.clear()
        if (directHotkeysEnabled) {
            for ((action, trigger) in directActionBindings) {
                if (trigger.isBlank()) continue
                val isPressed = pressedTokens.contains(trigger)
                if (action.isHoldAction) {
                    if (isPressed) activeHold.add(action)
                } else {
                    if (isPressed) {
                        if (!latchedDirectOneShot.contains(action)) {
                            latchedDirectOneShot.add(action)
                            triggered.add(action)
                        }
                    } else {
                        latchedDirectOneShot.remove(action)
                    }
                }
            }
        } else {
            latchedDirectOneShot.clear()
        }

        // Direct hotkeys (R2/L2/LC/RC) never block D-pad or A/B gameplay controls
        return HotkeyEvaluation(
            triggeredOneShot = triggered,
            activeHoldActions = activeHold,
            blockGameInput = false
        )
    }

    fun reset() {
        latchedOneShot.clear()
        latchedDirectOneShot.clear()
    }
}
