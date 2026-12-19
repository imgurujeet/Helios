package ai.achaialabs.helios.personalai.di

import ai.achaialabs.helios.personalai.data.PERSONAL_AI_DB_NAME
import ai.achaialabs.helios.personalai.data.PersonalAiDatabase
import ai.achaialabs.helios.personalai.engine.OnDeviceModel
import ai.achaialabs.helios.personalai.platform.AndroidGoogleSourceReader
import ai.achaialabs.helios.personalai.platform.GoogleApiFetcher
import ai.achaialabs.helios.personalai.platform.MlKitOnDeviceModel
import ai.achaialabs.helios.personalai.platform.AndroidOnDeviceModel
import ai.achaialabs.helios.personalai.platform.GemmaOnDeviceModel
import ai.achaialabs.helios.personalai.engine.PersonalAiConfig
import ai.achaialabs.helios.personalai.sources.GoogleSourceReader
import androidx.room.Room
import ai.achaialabs.helios.personalai.data.buildPersonalAiDatabase
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.Module
import org.koin.core.qualifier.named
import org.koin.dsl.module

actual val personalAiPlatformModule: Module = module {
    single<PersonalAiDatabase> {
        val context = androidContext()
        buildPersonalAiDatabase(
            Room.databaseBuilder<PersonalAiDatabase>(
                context = context,
                name = context.getDatabasePath(PERSONAL_AI_DB_NAME).absolutePath
            )
        )
    }
    single<OnDeviceModel> {
        AndroidOnDeviceModel(
            nano = MlKitOnDeviceModel(),
            gemma = GemmaOnDeviceModel(androidContext(), get<PersonalAiConfig>().gemmaModelUrl)
        )
    }
    single { GoogleApiFetcher(get(named(PERSONAL_AI_HTTP))) }
    single<GoogleSourceReader> { AndroidGoogleSourceReader(androidContext(), get()) }
}
