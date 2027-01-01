package com.objectlock.ai.core

enum class AnalysisEngine {
    OBJECT_TRACKING,
    HAND_TRACKING
}

class EngineSwitchboard(
    private val handlers: Map<AnalysisEngine, (String) -> Unit>
) {
    private val enabled = mutableSetOf<AnalysisEngine>()

    @Synchronized
    fun setEnabled(engine: AnalysisEngine, isEnabled: Boolean) {
        if (isEnabled && handlers.containsKey(engine)) {
            enabled.add(engine)
        } else {
            enabled.remove(engine)
        }
    }

    @Synchronized
    fun isEnabled(engine: AnalysisEngine): Boolean = engine in enabled

    fun dispatch(frameToken: String) {
        val engines = synchronized(this) { enabled.toList() }
        engines.forEach { engine ->
            val handler = synchronized(this) {
                if (engine in enabled) handlers[engine] else null
            }
            handler?.invoke(frameToken)
        }
    }
}
