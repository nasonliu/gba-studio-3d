package com.gbastudio.app

import android.app.Application
import com.gbastudio.app.cheats.CheatManager
import com.gbastudio.app.data.AppPreferences
import com.gbastudio.app.data.CatalogDatabase
import com.gbastudio.app.data.ExternalPackManager
import com.gbastudio.app.data.MediaPackReader
import com.gbastudio.app.data.PinyinSearchHelper
import com.gbastudio.app.data.RomScanner
import com.gbastudio.app.data.UserLibraryDatabase
import com.gbastudio.app.engine.DeviceProfile
import com.gbastudio.app.engine.DeviceProfileDetector
import com.gbastudio.app.engine.KpaProfileMode
import com.gbastudio.app.saves.SaveStateManager
import com.gbastudio.app.ui.audio.UiSoundPlayer

class GbaStudioApp : Application() {
    lateinit var prefs: AppPreferences
        private set
    lateinit var deviceProfile: DeviceProfile
        private set
    lateinit var catalogDb: CatalogDatabase
        private set
    lateinit var userDb: UserLibraryDatabase
        private set
    lateinit var externalPacks: ExternalPackManager
        private set
    lateinit var mediaPack: MediaPackReader
        private set
    lateinit var romScanner: RomScanner
        private set
    lateinit var saveManager: SaveStateManager
        private set
    lateinit var cheatManager: CheatManager
        private set
    lateinit var pinyinHelper: PinyinSearchHelper
        private set
    lateinit var uiSfx: UiSoundPlayer
        private set

    override fun onCreate() {
        super.onCreate()
        prefs = AppPreferences(this)
        refreshDeviceProfile()

        if (deviceProfile.isKonkrPocketAdvance && !prefs.kpaProfileInitialized) {
            prefs.applyKpaGoldenDefaults()
        }

        catalogDb = CatalogDatabase(this)
        userDb = UserLibraryDatabase(this)
        externalPacks = ExternalPackManager(this, prefs)
        mediaPack = MediaPackReader(this, deviceProfile.recommendedCacheKb).apply {
            setExternalPackManager(externalPacks)
        }
        romScanner = RomScanner(this, catalogDb, externalPacks)
        saveManager = SaveStateManager(this)
        cheatManager = CheatManager(catalogDb, userDb, externalPacks)
        pinyinHelper = PinyinSearchHelper(this)
        uiSfx = UiSoundPlayer(this, prefs)

        // Restore persisted external Pocket Museum ZIP mounts off the main thread
        Thread {
            externalPacks.restorePersistedPacks()
            mediaPack.clearCache()
        }.start()

        // Ensure built-in calibration card is immediately available out-of-the-box
        if (userDb.getAllRoms().isEmpty()) {
            userDb.replaceScannedRoms(listOf(romScanner.buildCalibrationEntry()))
        }
    }

    fun refreshDeviceProfile() {
        val mode = KpaProfileMode.fromId(prefs.kpaProfileMode)
        deviceProfile = DeviceProfileDetector.detectFromContext(this, mode)
    }
}
