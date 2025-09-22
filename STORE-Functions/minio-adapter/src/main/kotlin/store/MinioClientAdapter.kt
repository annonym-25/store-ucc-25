package store

import store.api.StoreClient
import store.api.retrieveFile
import store.api.storeFile
import io.minio.*
import io.minio.messages.*
import io.minio.messages.Retention
import okhttp3.Headers
import java.io.ByteArrayInputStream
import java.io.OutputStream

class MinioClientAdapter(val storeClient: StoreClient) : MinioClient {


    override fun getObject(args: GetObjectArgs?): GetObjectResponse {
        requireNotNull(args)
        val response = storeClient.retrieveFile { name = args.`object`() }
        return GetObjectResponse(
            Headers.Builder().build(),
            "store",
            "store",
            response.name,
            ByteArrayInputStream(response.content ?: ByteArray(0))
        )
    }

    override fun putObject(args: PutObjectArgs?): ObjectWriteResponse {
        requireNotNull(args)
        val content = args.stream().use { it.readAllBytes() }
        val response = storeClient.storeFile {
            name = args.`object`()
            this.content = content
        }
        return ObjectWriteResponse(
            Headers.Builder().build(),
            "store",
            "store",
            response.location,
            response.version?.toString() ?: "",
            response.version?.toString()
        )
    }

    override fun uploadObject(args: UploadObjectArgs?): ObjectWriteResponse? {
        //is the same as putObject but for files so skipped
        throw UnsupportedOperationException("not supported yet")
    }

    override fun downloadObject(args: DownloadObjectArgs?) {
        //is the same as putObject but for files so skipped
        throw UnsupportedOperationException("not supported yet")
    }

    override fun statObject(args: StatObjectArgs?): StatObjectResponse? {
        throw UnsupportedOperationException("not supported yet")
    }

    override fun copyObject(args: CopyObjectArgs?): ObjectWriteResponse? {
        throw UnsupportedOperationException("not supported yet")
    }

    override fun composeObject(args: ComposeObjectArgs?): ObjectWriteResponse? {
        throw UnsupportedOperationException("not supported yet")
    }

    override fun uploadSnowballObjects(args: UploadSnowballObjectsArgs?): ObjectWriteResponse? {
        throw UnsupportedOperationException("not supported yet")
    }

    override fun getPresignedObjectUrl(args: GetPresignedObjectUrlArgs?): String {
        throw UnsupportedOperationException("not supported yet")
    }

    override fun getPresignedPostFormData(policy: PostPolicy?): MutableMap<String?, String?> {
        throw UnsupportedOperationException("not supported yet")
    }

    override fun removeObject(args: RemoveObjectArgs?) {
        throw UnsupportedOperationException("not supported yet")
    }

    override fun removeObjects(args: RemoveObjectsArgs?): Iterable<Result<DeleteError?>?> {
        throw UnsupportedOperationException("not supported yet")
    }

    override fun restoreObject(args: RestoreObjectArgs?) {
        throw UnsupportedOperationException("not supported yet")
    }

    override fun listObjects(args: ListObjectsArgs?): Iterable<Result<Item?>?> {
        throw UnsupportedOperationException("not supported yet")
    }

    override fun listBuckets(): MutableList<Bucket?>? {
        throw UnsupportedOperationException("not supported yet")
    }

    override fun listBuckets(args: ListBucketsArgs?): MutableList<Bucket?>? {
        throw UnsupportedOperationException("not supported yet")
    }

    override fun bucketExists(args: BucketExistsArgs?): Boolean {
        return true
    }

    override fun makeBucket(args: MakeBucketArgs?) {
        //do nothing
    }

    override fun setBucketVersioning(args: SetBucketVersioningArgs?) {
        throw UnsupportedOperationException("not supported yet")
    }

    override fun getBucketVersioning(args: GetBucketVersioningArgs?): VersioningConfiguration? {
        throw UnsupportedOperationException("not supported yet")
    }

    override fun setObjectLockConfiguration(args: SetObjectLockConfigurationArgs?) {
        throw UnsupportedOperationException("not supported yet")
    }

    override fun deleteObjectLockConfiguration(args: DeleteObjectLockConfigurationArgs?) {
        throw UnsupportedOperationException("not supported yet")
    }

    override fun getObjectLockConfiguration(args: GetObjectLockConfigurationArgs?): ObjectLockConfiguration? {
        throw UnsupportedOperationException("not supported yet")
    }

    override fun setObjectRetention(args: SetObjectRetentionArgs?) {
        throw UnsupportedOperationException("not supported yet")
    }

    override fun getObjectRetention(args: GetObjectRetentionArgs?): Retention? {
        throw UnsupportedOperationException("not supported yet")
    }

    override fun enableObjectLegalHold(args: EnableObjectLegalHoldArgs?) {
        throw UnsupportedOperationException("not supported yet")
    }

    override fun disableObjectLegalHold(args: DisableObjectLegalHoldArgs?) {
        throw UnsupportedOperationException("not supported yet")
    }

    override fun isObjectLegalHoldEnabled(args: IsObjectLegalHoldEnabledArgs?): Boolean {
        throw UnsupportedOperationException("not supported yet")
    }

    override fun removeBucket(args: RemoveBucketArgs?) {
        throw UnsupportedOperationException("not supported yet")
    }

    override fun getBucketPolicy(args: GetBucketPolicyArgs?): String? {
        throw UnsupportedOperationException("not supported yet")
    }

    override fun setBucketPolicy(args: SetBucketPolicyArgs?) {
        throw UnsupportedOperationException("not supported yet")
    }

    override fun deleteBucketPolicy(args: DeleteBucketPolicyArgs?) {
        throw UnsupportedOperationException("not supported yet")
    }

    override fun setBucketLifecycle(args: SetBucketLifecycleArgs?) {
        throw UnsupportedOperationException("not supported yet")
    }

    override fun deleteBucketLifecycle(args: DeleteBucketLifecycleArgs?) {
        throw UnsupportedOperationException("not supported yet")
    }

    override fun getBucketLifecycle(args: GetBucketLifecycleArgs?): LifecycleConfiguration? {
        throw UnsupportedOperationException("not supported yet")
    }

    override fun getBucketNotification(args: GetBucketNotificationArgs?): NotificationConfiguration? {
        throw UnsupportedOperationException("not supported yet")
    }

    override fun setBucketNotification(args: SetBucketNotificationArgs?) {
        throw UnsupportedOperationException("not supported yet")
    }

    override fun deleteBucketNotification(args: DeleteBucketNotificationArgs?) {
        throw UnsupportedOperationException("not supported yet")
    }

    override fun getBucketReplication(args: GetBucketReplicationArgs?): ReplicationConfiguration? {
        throw UnsupportedOperationException("not supported yet")
    }

    override fun setBucketReplication(args: SetBucketReplicationArgs?) {
        throw UnsupportedOperationException("not supported yet")
    }

    override fun deleteBucketReplication(args: DeleteBucketReplicationArgs?) {
        throw UnsupportedOperationException("not supported yet")
    }

    override fun listenBucketNotification(args: ListenBucketNotificationArgs?): CloseableIterator<Result<NotificationRecords?>?> {
        throw UnsupportedOperationException("not supported yet")
    }

    override fun selectObjectContent(args: SelectObjectContentArgs?): SelectResponseStream {
        throw UnsupportedOperationException("not supported yet")
    }

    override fun setBucketEncryption(args: SetBucketEncryptionArgs?) {
        throw UnsupportedOperationException("not supported yet")
    }

    override fun getBucketEncryption(args: GetBucketEncryptionArgs?): SseConfiguration? {
        throw UnsupportedOperationException("not supported yet")
    }

    override fun deleteBucketEncryption(args: DeleteBucketEncryptionArgs?) {
        throw UnsupportedOperationException("not supported yet")
    }

    override fun getBucketTags(args: GetBucketTagsArgs?): Tags? {
        throw UnsupportedOperationException("not supported yet")
    }

    override fun setBucketTags(args: SetBucketTagsArgs?) {
        throw UnsupportedOperationException("not supported yet")
    }

    override fun deleteBucketTags(args: DeleteBucketTagsArgs?) {
        throw UnsupportedOperationException("not supported yet")
    }

    override fun getObjectTags(args: GetObjectTagsArgs?): Tags? {
        throw UnsupportedOperationException("not supported yet")
    }

    override fun setObjectTags(args: SetObjectTagsArgs?) {
        throw UnsupportedOperationException("not supported yet")
    }

    override fun deleteObjectTags(args: DeleteObjectTagsArgs?) {
        throw UnsupportedOperationException("not supported yet")
    }

    override fun setTimeout(connectTimeout: Long, writeTimeout: Long, readTimeout: Long) {
        //do nothing
    }

    override fun ignoreCertCheck() {
        //do nothing
    }

    override fun setAppInfo(name: String?, version: String?) {
        //do nothing
    }

    override fun traceOn(traceStream: OutputStream?) {
        //do nothing
    }

    override fun traceOff() {
        //do nothing
    }

    @Deprecated("see super")
    override fun enableAccelerateEndpoint() {
        //do nothing
    }

    @Deprecated("see super")
    override fun disableAccelerateEndpoint() {
        //do nothing
    }

    override fun enableDualStackEndpoint() {
        //do nothing
    }

    override fun disableDualStackEndpoint() {
        //do nothing
    }

    override fun enableVirtualStyleEndpoint() {
        //do nothing
    }

    override fun disableVirtualStyleEndpoint() {
        //do nothing
    }

    override fun setAwsS3Prefix(awsS3Prefix: String?) {
        //do nothing
    }

    override fun close() {
        //nothing to close
    }
}