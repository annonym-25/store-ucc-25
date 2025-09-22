package store.concurrency

class VersionConflictException(expected: Long, actual: Long) :
    RuntimeException("Version conflict: expected $expected, actual $actual")

class ResourceLockedException :
    RuntimeException("Resource is currently locked")