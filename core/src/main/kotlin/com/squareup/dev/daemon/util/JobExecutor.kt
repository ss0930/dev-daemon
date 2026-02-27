package com.squareup.dev.daemon.util

import com.squareup.dev.daemon.model.ExecuteRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.slf4j.Logger
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

data class RunningJob(
    val jobId: String,
    val process: Process?,
    val coroutineJob: Job,
)

interface JobExecutor {
    fun execute(
        jobName: String,
        request: ExecuteRequest,
    ): Job

    fun cancel(jobName: String): Boolean

    fun isRunning(jobName: String): Boolean

    companion object {
        fun create(
            logger: Logger,
            registry: JobStatusRegistry,
            processBuilder: DevDaemonProcessBuilder,
            workingDirectoryExpander: WorkingDirectoryExpander,
            exitCodeHandler: ProcessExitCodeHandler,
        ): JobExecutor =
            DefaultJobExecutor(
                logger = logger,
                registry = registry,
                processBuilder = processBuilder,
                workingDirectoryExpander = workingDirectoryExpander,
                exitCodeHandler = exitCodeHandler,
            )
    }
}

internal class DefaultJobExecutor(
    private val logger: Logger,
    private val registry: JobStatusRegistry,
    private val processBuilder: DevDaemonProcessBuilder,
    private val workingDirectoryExpander: WorkingDirectoryExpander,
    private val exitCodeHandler: ProcessExitCodeHandler,
) : JobExecutor {
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val runningJobs = ConcurrentHashMap<String, RunningJob>()

    override fun execute(
        jobName: String,
        request: ExecuteRequest,
    ): Job {
        cancelInternal(jobName)

        val jobId = UUID.randomUUID().toString()
        val source = request.source

        registry.setStatus(jobId, jobName, JobStatus.Started, source)
        logger.info("Job Name [$jobName] | Job ID [$jobId] | Action [Start] | Source [$source]")

        val file = workingDirectoryExpander.expand(request.workingDirectory)
        val command =
            mutableListOf<String>().apply {
                add(request.job)
                addAll(request.arguments)
                add("--source=${source.name}")
            }

        val coroutineJob =
            scope.launch {
                val process =
                    try {
                        processBuilder.buildProcess(root = file, command = command).start()
                    } catch (e: Exception) {
                        logger.error("Job [$jobName] failed to start: ${e.message}")
                        registry.setStatus(jobId, jobName, JobStatus.Failed, source)
                        runningJobs.remove(jobName)
                        return@launch
                    }

                runningJobs.computeIfPresent(jobName) { _, current ->
                    if (current.coroutineJob === coroutineContext[Job.Key]) {
                        RunningJob(jobId, process, current.coroutineJob)
                    } else {
                        current
                    }
                }

                try {
                    withTimeout(TimeUnit.MINUTES.toMillis(10)) {
                        logger.info("Executing job ${request.job}")

                        launch(Dispatchers.IO) {
                            try {
                                process.inputStream.bufferedReader().use { reader ->
                                    reader.lines().forEach { line -> logger.info(line) }
                                }
                            } catch (e: java.io.IOException) {
                                // Expected when the process is destroyed during cancellation.
                            }
                        }

                        val code =
                            withContext(Dispatchers.IO) {
                                process.waitFor()
                            }

                        exitCodeHandler.handleExitCode(
                            code = code,
                            jobId = jobId,
                            job = request.job,
                            jobName = jobName,
                        )
                    }
                } catch (e: CancellationException) {
                    logger.info("Job [$jobName] was cancelled")
                    destroyProcessTree(process)
                    registry.setStatus(jobId, jobName, JobStatus.Canceled, source)
                    throw e
                } catch (e: Exception) {
                    logger.error("Failed to execute ${request.job}", e)
                    registry.setStatus(jobId, jobName, JobStatus.Failed, source)
                } finally {
                    runningJobs.remove(jobName)
                }
            }

        runningJobs[jobName] = RunningJob(jobId, process = null, coroutineJob)
        return coroutineJob
    }

    override fun cancel(jobName: String): Boolean = cancelInternal(jobName)

    override fun isRunning(jobName: String): Boolean = runningJobs.containsKey(jobName)

    private fun cancelInternal(jobName: String): Boolean {
        val running = runningJobs.remove(jobName) ?: return false
        running.coroutineJob.cancel()
        running.process?.let { destroyProcessTree(it) }
        logger.info("Job [$jobName] cancelled")
        return true
    }

    private fun destroyProcessTree(process: Process) {
        process.toHandle().descendants().forEach { it.destroyForcibly() }
        process.destroyForcibly()
    }
}
