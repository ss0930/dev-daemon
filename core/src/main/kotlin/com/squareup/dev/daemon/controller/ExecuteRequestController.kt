package com.squareup.dev.daemon.controller

import com.squareup.dev.daemon.model.ExecuteRequest
import com.squareup.dev.daemon.service.RolesService
import com.squareup.dev.daemon.service.VpnCheckService
import com.squareup.dev.daemon.util.JobExecutor
import com.squareup.dev.daemon.util.isRoleValid
import org.slf4j.Logger

/**
 * [ExecuteRequestController] validates preconditions (VPN, feature flags, roles)
 * and delegates job execution and cancellation to [JobExecutor].
 */
class ExecuteRequestController(
    private val logger: Logger,
    private val jobExecutor: JobExecutor,
    private val rolesService: RolesService,
    private val vpnCheck: VpnCheckService,
) {
    suspend fun execute(request: ExecuteRequest) {
        if (!vpnCheck.isConnected()) {
            logger.info("Skipping job execution due to not connected to vpn!")
            return
        }

        if (!request.jobEnabled) {
            logger.info("Feature Flag for job [${request.jobName}] is disabled!")
            return
        }

        val userRoles = rolesService.getRoles()
        if (!isRoleValid(request.jobRoles, userRoles.map { it.slug })) {
            logger.info("User does not have role for job [${request.jobName}]!")
            return
        }

        logger.info("User has role and feature flag enabled for job [${request.jobName}]")
        jobExecutor.execute(request.jobName, request)
        logger.info("Executed ${request.jobName} job request")
    }

    fun cancel(jobName: String): Boolean {
        return jobExecutor.cancel(jobName)
    }
}
