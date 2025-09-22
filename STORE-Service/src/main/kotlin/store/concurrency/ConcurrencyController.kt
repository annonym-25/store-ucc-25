package store.concurrency

import store.key.Key
import java.time.Instant


/**
 * A concurrency controller that provides version-based optimistic concurrency control.
 * This controller only tracks version/timestamp information per key.
 *
 * IMPORTANT:
 * - It does NOT store or manage the underlying data.
 * - The developer is responsible for ensuring that the version is only updated
 *   after the associated data write has succeeded.
 * - This pattern ensures readers never observe a version newer than the actual data.
 *
 * The process is:
 * 1. check for fail-fast exit
 * 2. lock the key
 * 3. recheck
 * 4. update the underlying data
 * 5. update the timestamp
 * 6. release the lock
 *
 * For reading the version should be acquired before the data is read.
 * No locking is necessary
 */
interface ConcurrencyController {

    /**
     * Gets the current version (e.g., timestamp) for the given key.
     * Returns a default if the key has no version yet.
     */
    fun getVersion(key: Key): Long

    /**
     * Checks whether the expected version matches the current version.
     * Returns false if it does not match.
     *
     * This can be used as a fast-fail step that avoids acquiring a lock if there's already a version mismatch.
     */
    fun isVersionMatch(key: Key, expectedVersion: Long): Boolean

    /**
     * Attempts to acquire a short-lived lock for the given key.
     * Used to protect a write+version-update section from concurrent writes.
     *
     * Returns true if the lock was acquired, false if already locked.
     */
    fun acquireLock(key: Key, ttlMillis: Long = 100): Boolean

    /**
     * Releases a previously acquired lock for the given key.
     * Should always be called in a `finally` block after `acquireLock`.
     */
    fun releaseLock(key: Key): Boolean

    /**
     * Updates the version for the given key.
     *
     * Only call this **after** the corresponding data write has successfully completed.
     * Calling this too early will lead to readers observing an incorrect version of the data.
     */
    fun updateVersion(key: Key, newVersion: Long)


    /**
     * Utility that follows the standard process for writing something under concurrency control.
     */
    fun handleVersionedWrite(
        key: Key,
        version: Long?,
        writeAction: () -> Unit
    ): Long {
        if (version == null) {
            writeAction()
            val newVersion = Instant.now().toEpochMilli()
            updateVersion(key, newVersion)
            return newVersion
        }

        if (!isVersionMatch(key, version)) {
            throw VersionConflictException(getVersion(key), version)
        }
        if (!acquireLock(key)) {
            throw ResourceLockedException()
        }
        try {
            if (!isVersionMatch(key, version)) {
                throw VersionConflictException(getVersion(key), version)
            }
            writeAction()
            val newVersion = Instant.now().toEpochMilli()
            updateVersion(key, newVersion)
            return newVersion
        } finally {
            releaseLock(key)
        }
    }
}
