package com.squareup.dev.daemon.di

import com.squareup.dev.daemon.controller.ExecuteRequestController
import com.squareup.dev.daemon.location.GlobalScope
import com.squareup.dev.daemon.provider.ExecuteRequestProvider
import com.squareup.dev.daemon.service.GitProjectService
import com.squareup.dev.daemon.service.PeriodicJobService
import com.squareup.dev.daemon.service.SystemSleepService
import com.squareup.dev.daemon.util.DevDaemonProcessBuilder
import com.squareup.dev.daemon.util.GenericKoinModule.Companion.genericModule
import com.squareup.dev.daemon.util.JobBuilder
import com.squareup.dev.daemon.util.JobExecutor
import com.squareup.dev.daemon.util.ProcessExitCodeHandler
import com.squareup.dev.daemon.util.WorkingDirectoryExpander
import org.slf4j.Logger
import java.awt.Desktop

/**
 * [ApplicationComponent] provides the generic Koin modules for the DevDaemon framework.
 *
 * Company-specific bindings (FeatureFlagService, RolesService, VpnCheckService,
 * JobStatusRegistry, etc.) must be provided via [com.squareup.dev.daemon.DaemonPlugin].
 */
internal class ApplicationComponent(
    private val daemonLogger: Logger,
    private val globalScope: GlobalScope,
) {
    val utils =
        genericModule {
            single<Logger> { daemonLogger }
            single<GitProjectService> {
                GitProjectService.create(logger = get())
            }
            single<JobExecutor> {
                JobExecutor.create(
                    logger = get(),
                    registry = get(),
                    processBuilder = get(),
                    workingDirectoryExpander = get(),
                    exitCodeHandler = get(),
                )
            }
            single<PeriodicJobService> {
                PeriodicJobService(
                    logger = get(),
                    rolesService = get(),
                )
            }
            single<SystemSleepService> {
                SystemSleepService.create(
                    vpnCheck = get(),
                    logger = get(),
                    desktop = get(),
                )
            }
            single<Desktop> { Desktop.getDesktop() }
            single<DevDaemonProcessBuilder> { DevDaemonProcessBuilder.create() }
            single<JobBuilder> { JobBuilder.create(workingDirectoryExpander = get()) }
            single<WorkingDirectoryExpander> { WorkingDirectoryExpander.create(globalScope.userHome) }
            single<ExecuteRequestProvider> {
                ExecuteRequestProvider.create(featureFlagService = get(), jobBuilder = get())
            }
            single { ProcessExitCodeHandler(registry = get(), logger = get()) }
        }

    val controllers =
        genericModule {
            single {
                ExecuteRequestController(
                    logger = get(),
                    jobExecutor = get(),
                    rolesService = get(),
                    vpnCheck = get(),
                )
            }
        }

    val locations =
        genericModule {
            single { globalScope }
            single { globalScope.userHome }
        }
}
