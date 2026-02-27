package com.squareup.dev.daemon.configuration

import com.squareup.dev.daemon.location.GlobalScope
import com.squareup.dev.daemon.model.ExecuteRequest
import com.squareup.dev.daemon.util.JobExecutor
import org.slf4j.Logger

/**
 * Bridge: delegates to [JobExecutor.execute]. Will be removed in a follow-up PR.
 */
internal class JobExecutionConfiguration(
    private val logger: Logger,
    private val jobExecutor: JobExecutor,
) : Configuration<ExecuteRequest, GlobalScope> {
    override suspend fun applyFor(
        from: ExecuteRequest,
        to: GlobalScope,
    ): Status {
        jobExecutor.execute(from.jobName, from)
        return Status.VALID
    }
}
