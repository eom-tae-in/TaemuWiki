package ch42;

import static lab.Lab.*;
import java.net.URI;
import java.time.Duration;
import software.amazon.awssdk.auth.credentials.*;
import software.amazon.awssdk.core.checksums.*;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.*;
import software.amazon.awssdk.services.s3.model.*;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.*;

/** S3와 같은 약속을 지키는 저장소에 붙는 준비. 열쇠는 이 실험에서만 쓰는 가짜예요. */
final class Store {
    static final String BUCKET = "photos";
    static final AwsCredentialsProvider KEY = StaticCredentialsProvider.create(AwsBasicCredentials.create("lab", "labsecret"));
    static final S3Configuration PATH = S3Configuration.builder().pathStyleAccessEnabled(true).build();
    static final S3Client s3 = S3Client.builder().endpointOverride(URI.create(s3Url())).region(Region.US_EAST_1).credentialsProvider(KEY)
        .serviceConfiguration(PATH).requestChecksumCalculation(RequestChecksumCalculation.WHEN_REQUIRED).build();
    static final S3Presigner signer = S3Presigner.builder().endpointOverride(URI.create(s3Url())).region(Region.US_EAST_1).credentialsProvider(KEY)
        .serviceConfiguration(PATH).build();

    // #region sign
    /** 이 이름, 이 형식, 이 크기로, 이만큼의 시간 안에, 처음 한 번만 올릴 수 있는 주소 */
    static PresignedPutObjectRequest uploadUrl(String key, String type, long size,
                                               Duration life) {
        var put = PutObjectRequest.builder().bucket(BUCKET).key(key)
            .contentType(type).contentLength(size)
            .ifNoneMatch("*")                              // 이미 있으면 거절
            .build();
        return signer.presignPutObject(b -> b
            .signatureDuration(life).putObjectRequest(put));
    }
    // #endregion
    static PresignedGetObjectRequest viewUrl(String key, Duration life) {
        return signer.presignGetObject(b -> b.signatureDuration(life).getObjectRequest(g -> g.bucket(BUCKET).key(key)));
    }
    static void fresh() {
        try { s3.createBucket(b -> b.bucket(BUCKET)); } catch (BucketAlreadyOwnedByYouException | BucketAlreadyExistsException e) {
            for (var o : s3.listObjectsV2(b -> b.bucket(BUCKET)).contents()) s3.deleteObject(b -> b.bucket(BUCKET).key(o.key()));
        }
    }
    static boolean exists(String key) { try { s3.headObject(b -> b.bucket(BUCKET).key(key)); return true; } catch (NoSuchKeyException e) { return false; } }
    private Store() {}
}
