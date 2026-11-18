package io.github.chinokou.maipanel.tools.contractextract

import java.io.File
import java.nio.file.Files
import java.nio.file.Path
import java.util.Properties

internal fun replaySamples(
    root: Path,
    folder: Path,
    notes: MutableList<String>,
): Verdict {
    val suites =
        Properties().apply {
            Files
                .newBufferedReader(
                    root.resolve("tools/contract-extract/build/replay/classpaths.properties"),
                    Charsets.ISO_8859_1,
                ).use { load(it) }
        }
    check(suites.isNotEmpty()) { "没有登记离线样本用例" }
    var verdict = Verdict.PASSED
    for (suite in suites.stringPropertyNames().sorted()) {
        val classpath = folder.resolve("samples").toString() + File.pathSeparator + suites.getProperty(suite)
        val argsFile = folder.resolve("replay.args")
        val log = folder.resolve("$suite.txt")
        val java = Path.of(System.getProperty("java.home"), "bin", "java")
        try {
            Files.writeString(
                argsFile,
                "-cp\n\"${classpath.replace('\\', '/')}\"\nio.github.chinokou.maipanel.tools.contractextract.ReplayRunnerKt\n$suite\n",
            )
            val process =
                ProcessBuilder(
                    java.toString(),
                    "@$argsFile",
                ).directory(root.toFile()).redirectErrorStream(true).redirectOutput(log.toFile()).start()
            val exit = process.waitFor()
            if (exit == 0) {
                notes += "通过 · $suite"
            } else {
                if (exit == 3) {
                    verdict = Verdict.INCOMPATIBLE
                } else if (verdict == Verdict.PASSED) {
                    verdict = Verdict.UNVERIFIED
                }
                notes += "样本回放 · $suite · ${log.fileName}"
            }
        } finally {
            Files.deleteIfExists(argsFile)
        }
    }
    return verdict
}
