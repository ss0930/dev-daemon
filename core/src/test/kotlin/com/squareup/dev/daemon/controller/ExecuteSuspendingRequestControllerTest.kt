package com.squareup.dev.daemon.controller

import com.squareup.dev.daemon.catalog.Role
import com.squareup.dev.daemon.model.ExecuteRequest
import com.squareup.dev.daemon.model.Source
import com.squareup.dev.daemon.service.RolesService
import com.squareup.dev.daemon.service.VpnCheckService
import com.squareup.dev.daemon.util.JobExecutor
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import org.slf4j.Logger

class ExecuteSuspendingRequestControllerTest {
    private val logger: Logger = mock()
    private val jobExecutor: JobExecutor = mock()
    private val rolesService: RolesService = mock()
    private val vpnCheck: VpnCheckService = mock()

    private lateinit var subject: ExecuteRequestController

    @BeforeEach
    fun setUp() {
        subject =
            ExecuteRequestController(
                logger,
                jobExecutor,
                rolesService,
                vpnCheck,
            )
    }

    @Test
    fun `execute processes valid jobs and logs success`() =
        runTest {
            val request = createRequest(jobRoles = listOf("all"))
            whenever(vpnCheck.isConnected()).thenReturn(true)
            whenever(rolesService.getRoles()).thenReturn(listOf(Role("slug-1")))
            whenever(jobExecutor.execute(any(), any())).thenReturn(mock())

            subject.execute(request)

            verify(jobExecutor).execute(eq("test-job"), eq(request))
            verify(logger, times(1)).info("Executed test-job job request")
        }

    @Test
    fun `execute skips disabled jobs`() =
        runTest {
            val request = createRequest(jobEnabled = false)
            whenever(vpnCheck.isConnected()).thenReturn(true)

            subject.execute(request)

            verify(logger, times(1)).info("Feature Flag for job [test-job] is disabled!")
            verify(jobExecutor, never()).execute(any(), any())
        }

    @Test
    fun `execute with matching role slug`() =
        runTest {
            val request = createRequest(jobRoles = listOf("slug-1"))
            whenever(vpnCheck.isConnected()).thenReturn(true)
            whenever(rolesService.getRoles()).thenReturn(listOf(Role("slug-1")))
            whenever(jobExecutor.execute(any(), any())).thenReturn(mock())

            subject.execute(request)

            verify(logger, times(1)).info("Executed test-job job request")
        }

    @Test
    fun `execute with all role`() =
        runTest {
            val request = createRequest(jobRoles = listOf("all"))
            whenever(vpnCheck.isConnected()).thenReturn(true)
            whenever(rolesService.getRoles()).thenReturn(listOf(Role("slug-1")))
            whenever(jobExecutor.execute(any(), any())).thenReturn(mock())

            subject.execute(request)

            verify(logger, times(1)).info("User has role and feature flag enabled for job [test-job]")
            verify(logger, times(1)).info("Executed test-job job request")
        }

    @Test
    fun `execute with no matching role`() =
        runTest {
            val request = createRequest(jobRoles = listOf("slug-2"))
            whenever(vpnCheck.isConnected()).thenReturn(true)
            whenever(rolesService.getRoles()).thenReturn(listOf(Role("slug-1")))

            subject.execute(request)

            verify(logger, times(1)).info("User does not have role for job [test-job]!")
            verify(jobExecutor, never()).execute(any(), any())
        }

    @Test
    fun `execute with no vpn`() =
        runTest {
            val request = createRequest()
            whenever(vpnCheck.isConnected()).thenReturn(false)

            subject.execute(request)

            verify(logger, times(1)).info("Skipping job execution due to not connected to vpn!")
            verify(jobExecutor, never()).execute(any(), any())
        }

    @Test
    fun `cancel delegates to job executor`() {
        whenever(jobExecutor.cancel("test-job")).thenReturn(true)
        val result = subject.cancel("test-job")
        assert(result)
        verify(jobExecutor).cancel("test-job")
    }

    private fun createRequest(
        jobName: String = "test-job",
        jobEnabled: Boolean = true,
        jobRoles: List<String> = listOf("all"),
    ) = ExecuteRequest(
        arguments = emptyList(),
        source = Source.OnIdeBuildStart,
        job = "./test.sh",
        jobName = jobName,
        workingDirectory = ".",
        jobEnabled = jobEnabled,
        jobRoles = jobRoles,
    )
}
