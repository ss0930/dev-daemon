package com.squareup.dev.daemon.configuration

import com.squareup.dev.daemon.lock.LockFile
import com.squareup.dev.daemon.model.Source
import com.squareup.dev.daemon.util.JobExecutor
import org.slf4j.Logger

data class CancelConfigurationData(
    val jobName: String,
    val source: Source,
    val workingDirectory: String,
)

/**
 * [CancelConfiguration] cancels a running job by name.
 * Bridge: delegates to [JobExecutor.cancel]. Will be removed in a follow-up PR.
 */
internal class CancelConfiguration(
    private val logger: Logger,
    private val jobExecutor: JobExecutor,
) : Configuration<CancelConfigurationData, LockFile> {
    override suspend fun applyFor(
        from: CancelConfigurationData,
        to: LockFile,
    ): Status {
        logger.info("Cancelling ${from.jobName}...")
        jobExecutor.cancel(from.jobName)
        return Status.VALID
    }
}
