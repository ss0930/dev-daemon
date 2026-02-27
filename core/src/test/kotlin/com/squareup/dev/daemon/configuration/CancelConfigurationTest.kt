package com.squareup.dev.daemon.configuration

import com.squareup.dev.daemon.lock.LockFile
import com.squareup.dev.daemon.model.Source
import com.squareup.dev.daemon.util.JobExecutor
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.slf4j.Logger

class CancelConfigurationTest {
    private val logger: Logger = mock()
    private val jobExecutor: JobExecutor = mock()
    private val lockFile: LockFile = mock()
    private val subject: Configuration<CancelConfigurationData, LockFile> =
        CancelConfiguration(logger, jobExecutor)

    @Test
    fun `verify cancel delegates to job executor`() =
        runTest {
            val from =
                CancelConfigurationData(
                    jobName = "some-job",
                    source = Source.OnIdeBuildStart,
                    workingDirectory = "/some/path",
                )

            val result =
                subject.applyFor(
                    from = from,
                    to = lockFile,
                )

            assertEquals(Status.VALID, result)
            verify(logger).info("Cancelling some-job...")
            verify(jobExecutor).cancel("some-job")
        }
}
