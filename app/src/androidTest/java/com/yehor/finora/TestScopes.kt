package com.yehor.finora

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking

/**
 * Cancels the scope and waits until all its coroutines have finished. Call it in @After before
 * db.close(). A plain cancel() returns right away, so a shareIn/stateIn coroutine can still be
 * running a Room query when the database closes. That query then throws "connection pool has
 * been closed", nothing catches it, and the whole instrumentation process crashes.
 */
fun CoroutineScope.cancelAndJoinBlocking() {
    val job = coroutineContext.job
    runBlocking { job.cancelAndJoin() }
}
