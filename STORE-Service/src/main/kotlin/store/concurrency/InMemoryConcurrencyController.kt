package store.concurrency

import store.key.Key
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.locks.ReentrantLock

/**
 * Simple in memory concurrency controller. Usable for tests and where concurrency is not that important in case of data loss
 */
class InMemoryConcurrencyController : ConcurrencyController {

    private val versions = ConcurrentHashMap<String, Long>()
    private val locks = ConcurrentHashMap<String, LockEntry>()

    override fun getVersion(key: Key): Long {
        return versions[key.encoded()] ?: 0
    }

    override fun isVersionMatch(key: Key, expectedVersion: Long): Boolean {
        return getVersion(key) == expectedVersion
    }

    override fun acquireLock(key: Key, ttlMillis: Long): Boolean {
        val now = System.currentTimeMillis()
        val expiresAt = now + ttlMillis

        val newLockEntry = LockEntry(ReentrantLock(), expiresAt)

        val existingEntry = locks.compute(key.encoded()) { _, current ->
            if (current == null || current.isExpired()) {
                newLockEntry
            } else {
                current
            }
        }

        return if (existingEntry === newLockEntry) {
            newLockEntry.lock.lock()
            true
        } else {
            false
        }
    }

    override fun releaseLock(key: Key): Boolean {
        val entry = locks.remove(key.encoded()) ?: return false

        return try {
            if (entry.lock.isHeldByCurrentThread) {
                entry.lock.unlock()
                true
            } else {
                false
            }
        } catch (e: IllegalMonitorStateException) {
            false
        }
    }

    override fun updateVersion(key: Key, newVersion: Long) {
        versions[key.encoded()] = newVersion
    }

    private data class LockEntry(
        val lock: ReentrantLock,
        val expiresAt: Long
    ) {
        fun isExpired(): Boolean {
            return System.currentTimeMillis() > expiresAt
        }
    }
}
