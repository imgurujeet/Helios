package ai.achaialabs.helios.personalai.di

import ai.achaialabs.helios.personalai.data.ContextCloudSync
import ai.achaialabs.helios.personalai.data.PersonalContextRepository
import ai.achaialabs.helios.personalai.engine.GeminiOnlineEngine
import ai.achaialabs.helios.personalai.engine.LocalRulesEngine
import ai.achaialabs.helios.personalai.engine.OnDeviceModelEngine
import ai.achaialabs.helios.personalai.engine.PersonalAiEngineRouter
import ai.achaialabs.helios.personalai.sources.ContextImporter
import ai.achaialabs.helios.personalai.ui.MyContextViewModel
import ai.achaialabs.helios.personalai.ui.PersonalAiSettingsController
import ai.achaialabs.helios.personalai.ui.PersonalAiViewModel
import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json
import org.koin.core.module.Module
import org.koin.core.module.dsl.viewModel
import org.koin.core.qualifier.named
import org.koin.dsl.module

/**
 * Everything Personal AI needs. The host app must also load
 * [personalAiPlatformModule] and provide a `SupabaseClient`.
 *
 * Platform module provides:
 * - `PersonalAiDatabase` (not a `RoomDatabase.Builder`: Koin can't tell builders of
 *   different databases apart, so registering one would replace the app's own)
 * - `OnDeviceModel`
 * - `GoogleSourceReader`
 */
val personalAiModule: Module = module {
    single { PersonalContextRepository(get()) }

    single(named(PERSONAL_AI_HTTP)) {
        HttpClient {
            install(ContentNegotiation) {
                json(Json { ignoreUnknownKeys = true; explicitNulls = false })
            }
            install(HttpTimeout) {
                requestTimeoutMillis = 45_000
                connectTimeoutMillis = 15_000
            }
        }
    }

    single { LocalRulesEngine() }
    single { OnDeviceModelEngine(get()) }
    single { GeminiOnlineEngine(get(), get(named(PERSONAL_AI_HTTP))) }
    single { PersonalAiEngineRouter(get(), get(), get(), get()) }

    single { ContextCloudSync(get(), get()) }
    single { ContextImporter(get(), get()) }
    single { PersonalAiSettingsController(get(), get(), get(), get()) }

    viewModel { PersonalAiViewModel(get(), get(), get(), get(), get(), get()) }
    viewModel { MyContextViewModel(get(), get(), get(), get()) }
}

internal const val PERSONAL_AI_HTTP = "personalAiHttp"

/** Platform pieces (database location, on-device model, Google readers). */
expect val personalAiPlatformModule: Module
