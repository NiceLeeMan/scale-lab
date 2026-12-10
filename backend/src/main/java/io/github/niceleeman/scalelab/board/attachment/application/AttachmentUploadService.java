package io.github.niceleeman.scalelab.board.attachment.application;


import io.github.niceleeman.scalelab.board.attachment.api.dto.UploadPrepareRequest;
import io.github.niceleeman.scalelab.board.attachment.api.dto.UploadPreparedResponse;
import io.github.niceleeman.scalelab.board.attachment.infra.persist.entity.UploadRequest;
import io.github.niceleeman.scalelab.board.attachment.infra.persist.repository.UploadRequestRepository;
import jakarta.transaction.Transactional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.PutObjectPresignRequest;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.Map;
import java.util.UUID;

@Service
public class AttachmentUploadService {

    private final UploadRequestRepository uploadRequestRepository;
    private final FileMetaDataValidator fileMetaDataValidator;
    private final String bucket;
    private final S3Presigner s3Presigner;
    private final long uploadUrlValiditySeconds;

    private static final long UPLOAD_COMPLETE_LIMIT_MINUTES = 15L;

    public AttachmentUploadService(
            UploadRequestRepository uploadRequestRepository, FileMetaDataValidator fileMetaDataValidator,
            @Value("${storage.s3.bucket}") String bucket, S3Presigner s3Presigner,
            @Value("${storage.s3.upload-url-validity-seconds}") long uploadUrlValiditySeconds
    ) {
        this.uploadRequestRepository = uploadRequestRepository;
        this.fileMetaDataValidator = fileMetaDataValidator;
        this.bucket = bucket;
        this.s3Presigner = s3Presigner;
        this.uploadUrlValiditySeconds = uploadUrlValiditySeconds;
    }

    @Transactional
    public UploadPreparedResponse prepareUpload(Long userId,
                                                UploadPrepareRequest request){
        // 파일 메타데이터 검증
        String filename = fileMetaDataValidator.validate(request);

        // 저장 키와 기한 생성
        String storageKey = generateStorageKey();

        OffsetDateTime now = OffsetDateTime.now(ZoneId.of("Asia/Seoul"));
        OffsetDateTime uploadExpiresAt =
                now.plusSeconds(uploadUrlValiditySeconds);
        OffsetDateTime completeBefore =
                now.plusMinutes(UPLOAD_COMPLETE_LIMIT_MINUTES);

        // 내부 DTO 구성
        PreparedUploadData data = new PreparedUploadData(
                userId,
                filename,
                (long) request.sizeBytes(),
                request.contentType(),
                storageKey,
                uploadExpiresAt,
                completeBefore
        );

        UploadRequest uploadRequest = saveUploadRequest(data);

        // DB에 기록한 것과 같은 키로 URL 생성
        String uploadUrl = generatePresignedUploadUrl(
                request.contentType(),
                storageKey
        );

        // 응답 구성
        return new UploadPreparedResponse(
                uploadRequest.getUploadRequestId().toString(),
                uploadUrl,
                "PUT",
                Map.of(
                        "Content-Type", request.contentType(),
                        "If-None-Match", "*"
                ),
                uploadExpiresAt,
                completeBefore
        );

    }

    private UploadRequest saveUploadRequest(PreparedUploadData data) {
        UploadRequest uploadRequest = new UploadRequest(
                data.userId(),
                data.originalFilename(),
                data.declaredSizeBytes(),
                data.declaredContentType(),
                data.storageKey(),
                data.uploadExpiresAt(),
                data.completeBefore()
        );

        return uploadRequestRepository.save(uploadRequest);
    }

    //사전 서명 URL을 생성하는 메서드
    public String generatePresignedUploadUrl(String contentType, String storageKey) {

        // 어떤 업로드 요청을 허용할지 정의한다. (1)
        PutObjectRequest putObjectRequest = PutObjectRequest.builder()
                .bucket(bucket)
                .key(storageKey)
                .contentType(contentType)
                .ifNoneMatch("*") // 기존객체에 덮어쓰기 방지
                .build();

        // (1)에대한 서명의 유효기간을 정한다.
        PutObjectPresignRequest presignRequest = PutObjectPresignRequest.builder()
                .signatureDuration(Duration.ofSeconds(uploadUrlValiditySeconds))
                .putObjectRequest(putObjectRequest)
                .build();

        //
        return s3Presigner.presignPutObject(presignRequest)
                .url()
                .toString();
    }

    private String generateStorageKey(){
        return "uploads/" + UUID.randomUUID();
    }


}
