package io.github.niceleeman.scalelab.board.attachment.infra.storage;


import io.github.niceleeman.scalelab.board.attachment.domain.AttachmentErrorCode;
import io.github.niceleeman.scalelab.board.attachment.domain.AttachmentException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.core.ResponseInputStream;
import software.amazon.awssdk.core.exception.ApiCallAttemptTimeoutException;
import software.amazon.awssdk.core.exception.ApiCallTimeoutException;
import software.amazon.awssdk.core.exception.SdkClientException;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.*;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;

import java.time.Duration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Component
public class S3StorageClient {

    private static final Logger log = LoggerFactory.getLogger(S3StorageClient.class);
    private static final Duration DOWNLOAD_URL_VALIDITY = Duration.ofMinutes(5);
    private static final Duration DELETE_REQUEST_TIMEOUT = Duration.ofMinutes(3);

    private final S3Client s3Client;
    private final S3Presigner s3Presigner;
    private final String bucket;

    public S3StorageClient(
            S3Client s3Client,
            S3Presigner s3Presigner,
            @Value("${storage.s3.bucket}") String bucket
    ) {
        this.s3Client = s3Client;
        this.s3Presigner = s3Presigner;
        this.bucket = bucket;
    }

    public String createAttachmentAccessUrl(String storageKey) {
        GetObjectRequest getObjectRequest = GetObjectRequest.builder()
                .bucket(bucket)
                .key(storageKey)
                .build();

        GetObjectPresignRequest presignRequest = GetObjectPresignRequest.builder()
                .signatureDuration(DOWNLOAD_URL_VALIDITY)
                .getObjectRequest(getObjectRequest)
                .build();

        return s3Presigner.presignGetObject(presignRequest).url().toExternalForm();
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
                throw new AttachmentException(AttachmentErrorCode.UPLOADED_FILE_NOT_FOUND, e);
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
                throw new AttachmentException(AttachmentErrorCode.UPLOADED_FILE_NOT_FOUND, e);
            }

            throw e;

        }
    }

    public ObjectDeletionResult deleteObjects(List<String> storageKeys) {
        if (storageKeys.isEmpty()) {
            return new ObjectDeletionResult(Set.of(), Map.of());
        }
        if (storageKeys.size() > 1_000) {
            throw new IllegalArgumentException("S3 일괄 삭제는 최대 1,000개까지 요청할 수 있습니다.");
        }

        DeleteObjectsRequest request = createDeleteObjectsRequest(storageKeys);

        try {
            DeleteObjectsResponse response = s3Client.deleteObjects(request);
            Set<String> deletedKeys = new HashSet<>();
            Map<String, String> failedKeys = new HashMap<>();

            for (DeletedObject deleted : response.deleted()) {
                deletedKeys.add(deleted.key());
            }

            // 일괄 삭제 응답은 정상 수신했지만, 개별 키의 삭제가 실패한 경우를 처리한다.
            for (S3Error error : response.errors()) {
                if ("NoSuchKey".equals(error.code())) {
                    deletedKeys.add(error.key());
                } else {
                    failedKeys.put(error.key(), summarizeS3Error(error.code()));
                    log.warn("S3 객체 삭제 실패: storageKey={}, code={}, message={}",
                            error.key(), error.code(), error.message());
                }
            }

            return new ObjectDeletionResult(deletedKeys, failedKeys);
        } catch (SdkException e) {
            // 연결 실패·타임아웃·S3의 요청 전체 거절 등으로 호출 자체가 예외로 종료된 경우다.
            // 타임아웃은 실제 삭제 여부를 알 수 없지만, 현재 정책에서는 청크 전체를 실패로 기록한다.
            log.error("S3 일괄 삭제 요청 실패: bucket={}, storageKeys={}", bucket, storageKeys, e);
            String lastError = summarizeException(e);
            Map<String, String> failedKeys = new HashMap<>();
            for (String storageKey : storageKeys) {
                failedKeys.put(storageKey, lastError);
            }
            return new ObjectDeletionResult(Set.of(), failedKeys);
        }
    }

    private DeleteObjectsRequest createDeleteObjectsRequest(List<String> storageKeys) {
        // 삭제 대상 저장 키와 3분의 호출 제한 시간을 지정해 S3 일괄 삭제 요청 객체를 생성한다.
        return DeleteObjectsRequest.builder()
                .bucket(bucket)
                .delete(Delete.builder()
                        .objects(storageKeys.stream()
                                .map(key -> ObjectIdentifier.builder().key(key).build())
                                .toList())
                        .quiet(false)
                        .build())
                .overrideConfiguration(config -> config.apiCallTimeout(DELETE_REQUEST_TIMEOUT))
                .build();
    }

    /**
     * AWS SDK 예외 타입을 기준으로 타임아웃·S3 서비스·클라이언트 오류를 분류해 요약한다.
     * <p>요약 코드와 한국어 설명은 애플리케이션에서 정의하며, 미분류 예외는 {@code UNKNOWN}으로 처리한다.</p>
     *
     * @see <a href="https://docs.aws.amazon.com/java/api/latest/software/amazon/awssdk/services/s3/model/S3Exception.html">AWS SDK: S3 서비스 예외</a>
     * @see <a href="https://docs.aws.amazon.com/java/api/latest/software/amazon/awssdk/core/exception/SdkClientException.html">AWS SDK: 클라이언트 예외</a>
     */
    private String summarizeException(SdkException exception) {
        if (exception instanceof ApiCallTimeoutException || exception instanceof ApiCallAttemptTimeoutException) {
            return "TIMEOUT: S3 응답 대기 시간을 초과했습니다.";
        }
        if (exception instanceof S3Exception s3Exception) {
            String code = s3Exception.awsErrorDetails() == null
                    ? null : s3Exception.awsErrorDetails().errorCode();
            return summarizeS3Error(code);
        }
        if (exception instanceof SdkClientException) {
            return "CLIENT_ERROR: S3 연결 또는 요청 전송에 실패했습니다.";
        }
        return "UNKNOWN: 예상하지 못한 S3 삭제 오류입니다.";
    }

    /**
     * S3 공식 오류 코드를 권한·인증·버킷 부재·타임아웃·서비스 오류로 분류해 요약한다.
     * <p>한국어 설명은 애플리케이션에서 정의하며, 미분류 코드는 기본 설명, 누락 코드는 {@code UNKNOWN}을 사용한다.</p>
     *
     * @see <a href="https://docs.aws.amazon.com/AmazonS3/latest/developerguide/ErrorResponses.html">Amazon S3 공식 오류 코드</a>
     */
    private String summarizeS3Error(String code) {
        String errorCode = code == null || code.isBlank() ? "UNKNOWN" : code;
        String message = switch (errorCode) {
            case "AccessDenied", "AllAccessDisabled" -> "S3 객체 삭제 권한이 없습니다.";
            case "InvalidAccessKeyId", "SignatureDoesNotMatch", "ExpiredToken", "InvalidToken" ->
                    "S3 요청 인증에 실패했습니다.";
            case "NoSuchBucket" -> "S3 버킷이 존재하지 않습니다.";
            case "RequestTimeout", "RequestTimeoutException" -> "S3 응답 대기 시간을 초과했습니다.";
            case "InternalError", "ServiceUnavailable", "SlowDown" -> "S3 서비스 오류로 삭제에 실패했습니다.";
            default -> "S3 객체 삭제에 실패했습니다.";
        };
        return errorCode + ": " + message;
    }

}
