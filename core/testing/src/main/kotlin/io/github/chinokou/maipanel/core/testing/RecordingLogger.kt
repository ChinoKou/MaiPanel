package io.github.chinokou.maipanel.core.testing

import io.github.chinokou.maipanel.core.common.logging.Logger

/** 记录全部日志的测试替身。 */
public class RecordingLogger : Logger {
    /** 日志级别；[Logger] 接口不定义级别枚举，替身自带一个供断言使用。 */
    public enum class Level {
        Debug,
        Info,
        Warn,
        Error,
    }

    /** 一条日志。 */
    public data class LoggerEntry(
        val level: Level,
        val message: String,
        val error: Throwable?,
    )

    private val lock: Any = Any()
    private val mutableEntries: MutableList<LoggerEntry> = mutableListOf()

    /** 已记录的日志快照。 */
    public val entries: List<LoggerEntry>
        get() = synchronized(lock) { mutableEntries.toList() }

    override fun debug(message: String) {
        append(Level.Debug, message, null)
    }

    override fun info(message: String) {
        append(Level.Info, message, null)
    }

    override fun warn(
        message: String,
        error: Throwable?,
    ) {
        append(Level.Warn, message, error)
    }

    override fun error(
        message: String,
        error: Throwable?,
    ) {
        append(Level.Error, message, error)
    }

    private fun append(
        level: Level,
        message: String,
        error: Throwable?,
    ) {
        synchronized(lock) { mutableEntries += LoggerEntry(level, message, error) }
    }
}
