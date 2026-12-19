package ai.achaialabs.helios.heliosApp.di

import ai.achaialabs.helios.heliosApp.ui.personalai.AiChatAdsViewModel
import ai.achaialabs.helios.personalai.di.personalAiModule
import ai.achaialabs.helios.personalai.library.PromptLibrary
import ai.achaialabs.helios.heliosApp.data.repository.HeliosPromptLibrary
import ai.achaialabs.helios.personalai.engine.PersonalAiConfig
import ai.achaialabs.helios.personalai.di.personalAiPlatformModule
import ai.achaialabs.helios.heliosApp.data.cache.CacheMaintenance
import ai.achaialabs.helios.heliosApp.domain.usecase.video.LoadMoreVideoPromptsUseCase
import ai.achaialabs.helios.heliosApp.domain.usecase.video.ObserveVideoPromptsUseCase
import ai.achaialabs.helios.heliosApp.domain.usecase.video.RefreshVideoPromptsUseCase
import ai.achaialabs.helios.heliosApp.domain.usecase.video.SyncVideoRealtimeUseCase
import ai.achaialabs.helios.heliosApp.ui.videos.VideosViewModel
import ai.achaialabs.helios.heliosApp.ui.videos.reels.VideoReelsViewModel
import ai.achaialabs.helios.BuildKonfig
import ai.achaialabs.helios.heliosApp.core.network.createSupabaseClient
import ai.achaialabs.helios.heliosApp.data.local.database.PromptDatabase
import ai.achaialabs.helios.heliosApp.data.local.database.getDatabase
import ai.achaialabs.helios.heliosApp.data.local.database.getDatabaseBuilder
import ai.achaialabs.helios.heliosApp.data.local.datasource.*
import ai.achaialabs.helios.heliosApp.data.remote.datasource.AuthRemoteDataSource
import ai.achaialabs.helios.heliosApp.data.remote.datasource.AuthRemoteDataSourceImpl
import ai.achaialabs.helios.heliosApp.data.remote.datasource.ExploreRemoteDataSource
import ai.achaialabs.helios.heliosApp.data.remote.datasource.PromptRemoteDataSource
import ai.achaialabs.helios.heliosApp.data.remote.datasource.PromptRemoteDataSourceImpl
import ai.achaialabs.helios.heliosApp.data.remote.datasource.ToolRemoteDataSource
import ai.achaialabs.helios.heliosApp.data.repository.AuthRepositoryImpl
import ai.achaialabs.helios.heliosApp.data.repository.ExploreRepositoryImpl
import ai.achaialabs.helios.heliosApp.data.repository.PromptDetailRepositoryImpl
import ai.achaialabs.helios.heliosApp.data.repository.PromptRepositoryImpl
import ai.achaialabs.helios.heliosApp.domain.repository.AuthRepository
import ai.achaialabs.helios.heliosApp.domain.repository.ExploreRepository
import ai.achaialabs.helios.heliosApp.domain.repository.PromptDetailRepository
import ai.achaialabs.helios.heliosApp.domain.repository.PromptRepository
import ai.achaialabs.helios.heliosApp.domain.usecase.*
import ai.achaialabs.helios.heliosApp.domain.usecase.auth.*
import ai.achaialabs.helios.heliosApp.domain.usecase.explore.ObserveExploreFeedUseCase
import ai.achaialabs.helios.heliosApp.domain.usecase.explore.SyncExploreFeedUseCase
import ai.achaialabs.helios.heliosApp.app.MainViewModel
import ai.achaialabs.helios.heliosApp.data.local.AppPreference
import ai.achaialabs.helios.heliosApp.data.local.dao.HomeFeedDao
import ai.achaialabs.helios.heliosApp.data.remote.service.SubscriptionManager
import ai.achaialabs.helios.heliosApp.data.repository.NotificationRepositoryImpl
import ai.achaialabs.helios.heliosApp.domain.repository.NotificationRepository
import ai.achaialabs.helios.heliosApp.domain.service.AdFreeAccessManager
import ai.achaialabs.helios.heliosApp.domain.usecase.fcm.UpdateFcmTokenUseCase
import ai.achaialabs.helios.heliosApp.domain.usecase.review.LaunchReviewUseCase
import ai.achaialabs.helios.heliosApp.domain.usecase.update.CheckForUpdateUseCase
import ai.achaialabs.helios.heliosApp.domain.usecase.viewall.ObservePromptsByCategoryUseCase
import ai.achaialabs.helios.heliosApp.domain.usecase.viewall.SyncPromptsByCategoryUseCase
import ai.achaialabs.helios.heliosApp.ui.explore.ExploreViewModel
import ai.achaialabs.helios.heliosApp.ui.favourite.FavouriteViewModel
import ai.achaialabs.helios.heliosApp.ui.home.HomeViewModel
import ai.achaialabs.helios.heliosApp.ui.onboarding.LoginViewModel
import ai.achaialabs.helios.heliosApp.ui.profile.ProfileViewModel
import ai.achaialabs.helios.heliosApp.ui.promptDetail.PromptDetailViewModel
import ai.achaialabs.helios.heliosApp.ui.search.SearchViewModel
import ai.achaialabs.helios.heliosApp.ui.viewall.ViewAllViewModel
import androidx.navigation3.runtime.NavKey
import com.revenuecat.purchases.kmp.Purchases
import com.revenuecat.purchases.kmp.PurchasesConfiguration
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module
import ai.achaialabs.helios.heliosApp.data.remote.editor.EditorApi
import ai.achaialabs.helios.heliosApp.data.remote.editor.createEditorHttpClient
import ai.achaialabs.helios.heliosApp.data.repository.EditorRepositoryImpl
import ai.achaialabs.helios.heliosApp.domain.repository.EditorRepository
import ai.achaialabs.helios.heliosApp.editor.editorPlatformModule
import ai.achaialabs.helios.heliosApp.ui.videos.create.CreateVideoViewModel
import ai.achaialabs.helios.heliosApp.ui.videos.myedits.MyEditsViewModel
import org.koin.plugin.module.dsl.viewModel
import kotlin.coroutines.EmptyCoroutineContext.get

val appModule = module {
    // Helios Personal AI feature module (its own DB, engines and screens).
    includes(personalAiModule, personalAiPlatformModule)
    single<PromptLibrary> { HeliosPromptLibrary(get(), get()) }
    single {
        PersonalAiConfig(
            // Public Gemma 3 1B (int4) LiteRT-LM file; GEMMA_MODEL_URL in local.properties overrides it.
            gemmaModelUrl = BuildKonfig.GEMMA_MODEL_URL.ifBlank { PUBLIC_GEMMA_URL }
        )
    }


    // Supabase
    single { createSupabaseClient() }
    single { AppPreference(get()) }

    // AI video editor ("Create with this style"). Blank EDITOR_API_URL hides it.
    includes(editorPlatformModule)
    single { EditorApi(createEditorHttpClient(), BuildKonfig.EDITOR_API_URL, get()) }
    single<EditorRepository> { EditorRepositoryImpl(get(), get<AppPreference>().store) }
    viewModel { CreateVideoViewModel(get(), get()) }
    viewModel { MyEditsViewModel(get(), get()) }
    // Database
    single { getDatabaseBuilder() }
    single { getDatabase(get()) }
    single { get<PromptDatabase>().promptDao() }
    single { get<PromptDatabase>().homeHeroDao() }
    single { get<PromptDatabase>().userDao() }
    single { get<PromptDatabase>().exploreDao() }
    single { get<PromptDatabase>().toolDao() }
    single { get<PromptDatabase>().cacheDao() }
    single { CacheMaintenance(cacheDao = get(), crashlytics = get()) }
    single<HomeFeedDao> {
        get<PromptDatabase>().homeFeedDao()
    }


    single {
        if (!Purchases.isConfigured) {
            Purchases.configure(
                PurchasesConfiguration.Builder(BuildKonfig.REVENUECAT_API_KEY).build()
            )
        }
        SubscriptionManager(get()) }

    // Local Data Sources
    single<PromptLocalDataSource> { PromptLocalDataSourceImpl(get()) }
    single<HomeFeedLocalDataSource> { HomeFeedLocalDataSourceImpl(get()) }
    single<HomeHeroLocalDataSource> { HomeHeroLocalDataSourceImpl(get()) }
    single<AuthLocalDataSource> { AuthLocalDataSourceImpl(userDao = get()) }



    // Remote Data Sources
    single<AuthRemoteDataSource> { AuthRemoteDataSourceImpl(get(),get()) }
    single<PromptRemoteDataSource> { PromptRemoteDataSourceImpl(get(),) }
    single<ExploreRemoteDataSource> { ExploreRemoteDataSource(get(),get()) }
    single<ToolRemoteDataSource> { ToolRemoteDataSource(get()) }


    // Repositories
    single<PromptRepository> {
        PromptRepositoryImpl(
            get(),
            get(),
            get(),
            get(),
            get(),
            get()
        )
    }
    single<AuthRepository> {
        AuthRepositoryImpl(get(), get(), get(),get())
    }
    single<ExploreRepository> {
        ExploreRepositoryImpl(get(), get(),get())
    }
    single<PromptDetailRepository>{
        PromptDetailRepositoryImpl(get(), get(),get())
    }
    single<NotificationRepository> {
        NotificationRepositoryImpl(
            supabase = get(),
            authRepository = get()
        )
    }
    single {
        AdFreeAccessManager(
            appPreference = get(),
            remoteConfigService = get()
        )
    }

    // Use Cases
    factory { RefreshHomeDataUseCase(get()) }
    factory { GetHomePromptsUseCase(get()) }
    factory { GetHomeHeroesUseCase(get()) }
    factory { SyncHomePromptsUseCase(get()) }
    factory { ToggleLikeUseCase(get()) }
    factory { ToggleBookmarkUseCase(get()) }
    factory { IsLoggedInUseCase(get()) }
    factory { LoginUseCase(get()) }
    factory { LogoutUseCase(get()) }
    factory { SyncUserUseCase(get()) }
    factory {
        GetCurrentUserUseCase(get())
    }
    factory {
        ObserveExploreFeedUseCase(get())
    }
    factory {
        SyncExploreFeedUseCase(get())
    }
    factory {
        ObservePromptsByCategoryUseCase(get())
    }
    factory {
        SyncPromptsByCategoryUseCase(get())
    }
    factory {
        ObserveToolsUseCase(get())
    }
    factory {
        SyncToolsUseCase(get())
    }
    factory {
        SearchPromptsUseCase(get())
    }
    factory {
        GetLikedPromptsUseCase(get())
    }
    factory {
        GetPremiumStatusUseCase(get())
    }
    factory {
        UpdateFcmTokenUseCase(get())
    }
    factory {
        GetRemixPromptsUseCase(
            repository = get()
        )
    }
    factory {
        ObservePromptByIdUseCase(get())
    }
    factory {
        LaunchReviewUseCase(get())
    }

    factory {
        CheckForUpdateUseCase(get())
    }
    factory {
        ObserveRealtimeChangesUseCase(get())
    }



    // ViewModels
    viewModel {
        HomeViewModel(get(), get(),get(), get(), get(),get(),get(),get(),get(),get(),get(),get(),get())
    }

    viewModel {
        LoginViewModel(get(), get(),get(),get())
    }

    viewModel {
        ExploreViewModel(get(), get(), get(),get(),get(),
        get())
    }
    viewModel { (id: String, name: String) ->
        ViewAllViewModel(
            categoryId = id,
            categoryName = name,
            observePrompts = get(),
            syncPrompts = get(),
            get(),
            get(),
            get()
        )
    }

    viewModel {
        PromptDetailViewModel(
           // categoryId = categoryId, // Passed straight from the UI
            observePromptsByCategoryUseCase = get(), // The new UseCase we added!
          //  getHomePromptsUseCase = get(),
            observeToolsUseCase = get(),
            syncToolsUseCase = get(),
            toggleLikeUseCase = get(),
            toggleBookmarkUseCase = get(),
            getCurrentUserUseCase = get(),
            adManager = get(),
            inAppMessagingService = get(),
            observePromptByIdUseCase = get(),
            adFreeAccessManager = get(),
            remoteConfigService = get()

        )
    }

    viewModel{
        ProfileViewModel(get(), get(), get(), get(),get(),get())
    }

    // Videos tab + reels
    factory { ObserveVideoPromptsUseCase(get()) }
    factory { RefreshVideoPromptsUseCase(get()) }
    factory { LoadMoreVideoPromptsUseCase(get()) }
    factory { SyncVideoRealtimeUseCase(get()) }
    viewModel {
        VideosViewModel(
            observeVideoPrompts = get(),
            refreshVideoPrompts = get(),
            loadMoreVideoPrompts = get(),
            syncVideoRealtime = get(),
            getPremiumStatus = get(),
            adManager = get(),
            analytics = get()
        )
    }
    viewModel {
        VideoReelsViewModel(
            observeVideoPrompts = get(),
            refreshVideoPrompts = get(),
            observePromptById = get(),
            loadMoreVideoPrompts = get(),
            toggleLikeUseCase = get(),
            observeToolsUseCase = get(),
            syncToolsUseCase = get(),
            getPremiumStatus = get(),
            adManager = get(),
            adFreeAccessManager = get(),
            remoteConfigService = get(),
            analytics = get(),
            editorRepository = get(),
            editJobScheduler = get()
        )
    }

    viewModel {
        MainViewModel(get(),get(),get(), get(), get(), get(),get(),get(),get(),get(),get(),get(),get(),get())
    }


    viewModel{
        SearchViewModel(get())
    }
    viewModel {
        FavouriteViewModel(get(), get())
    }
    viewModel {
        AiChatAdsViewModel(get(), get(), get())
    }
}

private const val PUBLIC_GEMMA_URL =
    "https://huggingface.co/moxley321/gemma_3_1b/resolve/main/Gemma3-1B-IT_multi-prefill-seq_q4_ekv4096.litertlm"
