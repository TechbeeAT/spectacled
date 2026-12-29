package at.techbee.spectacled.screens.core.koin

import at.techbee.spectacled.screens.about.presentation.AboutViewModel
import at.techbee.spectacled.screens.account.presentation.AccountListViewModel
import at.techbee.spectacled.screens.core.MoveIcalEntriesUseCase
import at.techbee.spectacled.screens.core.SetTaskDoneUseCase
import at.techbee.spectacled.screens.core.getPlatform
import at.techbee.spectacled.screens.core.alarm.AlarmCoordinator
import at.techbee.spectacled.screens.core.data.HttpClientFactory
import at.techbee.spectacled.screens.core.data.ai.AiHttpClient
import at.techbee.spectacled.screens.core.data.UserAppPreferencesStore
import at.techbee.spectacled.screens.core.data.WebProxyPolicy
import at.techbee.spectacled.screens.core.data.getPlatformEngine
import at.techbee.spectacled.screens.core.data.repository.CalendarRepositoryImpl
import at.techbee.spectacled.screens.core.data.repository.IcalEntryRepositoryImpl
import at.techbee.spectacled.screens.core.data.webdav.DefaultWebDavRemoteCalendarDataSource
import at.techbee.spectacled.screens.core.data.webdav.DefaultWebDavRemoteIcalEntryDataSource
import at.techbee.spectacled.screens.core.data.webdav.WebDavRemoteCalendarDataSource
import at.techbee.spectacled.screens.core.data.webdav.WebDavRemoteIcalEntryDataSource
import at.techbee.spectacled.screens.core.domain.repository.CalendarRepository
import at.techbee.spectacled.screens.core.domain.repository.IcalEntryRepository
import at.techbee.spectacled.screens.core.presentation.ScrollToEntryRequests
import at.techbee.spectacled.screens.details.presentation.DetailsViewModel
import at.techbee.spectacled.screens.list.presentation.ListViewModel
import org.koin.core.module.Module
import org.koin.core.module.dsl.bind
import org.koin.core.module.dsl.singleOf
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val sharedModule = module {
    single {
        val preferences = get<UserAppPreferencesStore>()
        HttpClientFactory.create(
            engine = getPlatformEngine(),
            // No proxy until the user picks one: on the web that makes an unconfigured app fail
            // visibly at the browser instead of quietly aiming at a localhost that is not running.
            // Off the official origin, no proxy is also a deliberate choice: a direct connection to a
            // same-origin or CORS-enabled CalDAV server (see WebProxyPolicy).
            proxyUrlProvider = { WebProxyPolicy.effectiveProxyUrl(getPlatform().webOrigin, preferences.userProxyServer) }
        )
    }
    // AI requests get their own client: never proxied, longer timeouts (see AiHttpClient).
    single { AiHttpClient.create(getPlatformEngine()) }
    singleOf(::CalendarRepositoryImpl) { bind<CalendarRepository>() }
    singleOf(::IcalEntryRepositoryImpl) { bind<IcalEntryRepository>() }

    singleOf(::DefaultWebDavRemoteCalendarDataSource) { bind<WebDavRemoteCalendarDataSource>() }
    singleOf(::DefaultWebDavRemoteIcalEntryDataSource) { bind<WebDavRemoteIcalEntryDataSource>() }

    singleOf(::MoveIcalEntriesUseCase)
    // Shared by the details and the list screen, see ScrollToEntryRequests.
    singleOf(::ScrollToEntryRequests)
    singleOf(::SetTaskDoneUseCase)
    // Not singleOf: Koin would try to resolve the defaulted Clock parameter too.
    single { AlarmCoordinator(get(), get()) }

    viewModelOf(::ListViewModel)
    viewModelOf(::AccountListViewModel)
    viewModelOf(::DetailsViewModel)
    viewModelOf(::AboutViewModel)

    includes(platformModule)
}

expect val platformModule: Module