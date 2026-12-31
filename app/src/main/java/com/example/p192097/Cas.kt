package com.example.p192097

import android.content.Context
import com.chaquo.python.Python
import com.chaquo.python.android.AndroidPlatform
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.withContext

/** SymPy（Python）入口，单线程执行 */
internal object Cas {
    @OptIn(ExperimentalCoroutinesApi::class)
    private val dispatcher = Dispatchers.Default.limitedParallelism(1)

    private fun module(context: Context) = run {
        if (!Python.isStarted()) Python.start(AndroidPlatform(context.applicationContext))
        Python.getInstance().getModule("cas")
    }

    /** 启动时预热，首次导入 SymPy 需要几秒 */
    suspend fun warmUp(context: Context) = withContext(dispatcher) {
        try {
            module(context)
        } catch (_: Throwable) {
        }
    }

    suspend fun run(context: Context, expr: String): String = withContext(dispatcher) {
        try {
            module(context).callAttr("run", expr).toString()
        } catch (_: Throwable) {
            ""
        }
    }

    suspend fun steps(context: Context, expr: String): String = withContext(dispatcher) {
        try {
            module(context).callAttr("steps", expr).toString()
        } catch (_: Throwable) {
            "暂时写不出过程"
        }
    }

    suspend fun solveSystem(context: Context, sides: List<String>): String = withContext(dispatcher) {
        try {
            module(context).callAttr("solve_system", *sides.toTypedArray()).toString()
        } catch (_: Throwable) {
            "暂时解不出"
        }
    }

    suspend fun solveInequalities(context: Context, parts: List<String>): String = withContext(dispatcher) {
        try {
            module(context).callAttr("solve_inequalities", *parts.toTypedArray()).toString()
        } catch (_: Throwable) {
            "暂时解不出"
        }
    }

    suspend fun solve(context: Context, left: String, right: String): String = withContext(dispatcher) {
        try {
            module(context).callAttr("solve_equation", left, right).toString()
        } catch (_: Throwable) {
            "暂时解不出"
        }
    }
}
