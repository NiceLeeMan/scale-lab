package io.github.niceleeman.scalelab.board.attachment.infra.storage;


import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.core.ResponseInputStream;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.*;

@Component
public class S3StorageClient {

    private final S3Client s3Client;
    private final String bucket;

    public S3StorageClient(S3Client s3Client, @Value("${storage.s3.bucket}") String bucket) {
        this.s3Client = s3Client;
        this.bucket = bucket;
    }

    public StoredObjectMetadata getObjectMetadata(String storageKey){

        HeadObjectRequest request = HeadObjectRequest.builder()
                .bucket(bucket)
                .key(storageKey)
                .build();

        try{
            HeadObjectResponse response = s3Client.headObject(request);
            return new StoredObjectMetadata(response.contentLength());

        }catch (S3Exception e) {
            if (e.statusCode() == 404) {
                throw new IllegalArgumentException(
                        "업로드된 원본이 존재하지 않습니다.", e);
            }
            throw e;
        }

    }

    public ResponseInputStream<GetObjectResponse> getObjectContent(String storageKey) {

        GetObjectRequest request = GetObjectRequest.builder()
                .bucket(bucket)
                .key(storageKey)
                .build();

        try {
            return s3Client.getObject(request);
        } catch (S3Exception e) {
            if (e.statusCode() == 404) {
                throw new IllegalArgumentException(
                        "업로드된 원본이 존재하지 않습니다.", e);
            }

            throw e;

        }
    }


}
