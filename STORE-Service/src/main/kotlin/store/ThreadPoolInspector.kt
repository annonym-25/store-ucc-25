package store

import io.quarkus.runtime.ExecutorRecorder
import io.quarkus.runtime.StartupEvent
import io.vertx.core.Vertx
import jakarta.enterprise.context.ApplicationScoped
import jakarta.enterprise.event.Observes
import jakarta.inject.Inject
import org.slf4j.Logger
import org.slf4j.LoggerFactory
import java.util.concurrent.Executor
import java.util.concurrent.ForkJoinPool
import java.util.concurrent.ThreadPoolExecutor

@ApplicationScoped
class ThreadPoolInspector {
    @Inject
    lateinit var vertx: Vertx

    companion object {
        val log: Logger = LoggerFactory.getLogger(this::class.java.name)
    }

    fun onStart(@Observes ev: StartupEvent?) {
        val availableProcessors = Runtime.getRuntime().availableProcessors()

        log.info("Available CPUs: $availableProcessors")

        log.info("Quarkus core thread pool (ForkJoinPool):")
        log.info(" - parallelism: " + ForkJoinPool.commonPool().getParallelism())

        val executor: Executor? = ExecutorRecorder.getCurrent()

        if (executor is ThreadPoolExecutor) {
            log.info("[Core] Pool size: " + executor.corePoolSize)
            log.info("[Core] Max pool size: " + executor.maximumPoolSize)
            log.info("[Core] Queue size: " + executor.queue.size)
        }
    }
}