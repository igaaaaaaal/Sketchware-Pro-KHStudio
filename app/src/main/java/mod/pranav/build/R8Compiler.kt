package mod.pranav.build

import a.a.a.yq
import android.os.Process
import com.android.tools.r8.CompilationMode
import com.android.tools.r8.OutputMode
import com.android.tools.r8.R8
import com.android.tools.r8.R8Command
import com.android.tools.r8.origin.Origin
import com.google.firebase.crashlytics.FirebaseCrashlytics
import mod.hey.studios.project.proguard.ProguardHandler
import java.io.File
import java.nio.file.Paths
import java.util.concurrent.Executors

class R8Compiler(
    private val rules: MutableList<String>,
    private val configs: Array<String>,
    val libs: Array<String>,
    private val inputs: Array<String>,
    private val minApi: Int,
    val yq: yq
) {

    fun compile() {
        val outputDir = File(yq.binDirectoryPath, "dex")
        outputDir.deleteRecursively()
        outputDir.mkdirs()

        val mappingFile = File(yq.proguardMappingPath)
        mappingFile.parentFile?.mkdirs()

        val validInputs = inputs.filter { it.isNotBlank() && File(it).exists() }
        val validConfigs = configs.filter { it.isNotBlank() && File(it).exists() }
        val validLibs = libs.filter { it.isNotBlank() && File(it).exists() }

        val command = R8Command.builder()
            .addProgramFiles(validInputs.map { Paths.get(it) })
            .addProguardConfiguration(rules, Origin.unknown())
            .addProguardConfigurationFiles(validConfigs.map { Paths.get(it) })
            .setProguardMapOutputPath(mappingFile.toPath())
            .setMinApiLevel(minApi)
            .addLibraryFiles(validLibs.map { Paths.get(it) })
            .setOutput(outputDir.toPath(), OutputMode.DexIndexed)
            .setMode(CompilationMode.RELEASE)
            .build()

        /*
         * By default, R8 uses every CPU core, which heats up phones and multiplies peak memory use.
         * Use a few low priority threads instead, it's slower but much cooler and more stable.
         */
        val threads = ProguardHandler(yq.sc_id).getR8Threads().coerceAtLeast(1)
        fun telemetry(stage: String, elapsedMs: Long = -1L) {
            try {
                val runtime = Runtime.getRuntime()
                val usedMb = (runtime.totalMemory() - runtime.freeMemory()) / (1024L * 1024L)
                val maxMb = runtime.maxMemory() / (1024L * 1024L)
                val active = Thread.activeCount()
                val timePart = if (elapsedMs >= 0L) " elapsed=${elapsedMs}ms" else ""
                println("R8Compiler $stage: activeThreads=$active workerThreads=$threads heapUsed=${usedMb}MB/${maxMb}MB$timePart")
                FirebaseCrashlytics.getInstance().apply {
                    setCustomKey("telemetry_stage", stage)
                    setCustomKey("active_threads", active)
                    setCustomKey("shrinker_worker_threads", threads)
                    setCustomKey("heap_used_mb", usedMb)
                    setCustomKey("heap_max_mb", maxMb)
                    if (elapsedMs >= 0L) setCustomKey("r8_elapsed_ms", elapsedMs)
                }
            } catch (_: Throwable) {
            }
        }

        val startMs = System.currentTimeMillis()
        System.gc()
        telemetry("r8_run_start")
        val executor = Executors.newFixedThreadPool(threads) { runnable ->
            Thread {
                Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND)
                runnable.run()
            }
        }

        try {
            R8.run(command, executor)
            telemetry("r8_run_success", System.currentTimeMillis() - startMs)
        } catch (t: Throwable) {
            telemetry("r8_run_failure", System.currentTimeMillis() - startMs)
            try {
                val crashlytics = FirebaseCrashlytics.getInstance()
                crashlytics.setCustomKey("compiler_phase", "R8.run")
                crashlytics.setCustomKey("r8_threads", threads)
                crashlytics.setCustomKey("r8_min_api", minApi)
                crashlytics.setCustomKey("r8_inputs_count", validInputs.size)
                crashlytics.setCustomKey("r8_libs_count", validLibs.size)
                crashlytics.log("R8.run failed with ${t.javaClass.simpleName}: ${t.message}")
                crashlytics.recordException(t)
            } catch (_: Throwable) {
            }
            throw t
        } finally {
            executor.shutdown()
        }
    }
}
