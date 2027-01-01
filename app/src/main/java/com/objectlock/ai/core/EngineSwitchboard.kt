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

    @Synchronized
    fun dispatch(frameToken: String) {
        enabled.toList().forEach { engine ->
            if (engine in enabled) handlers[engine]?.invoke(frameToken)
        }
    }
}
