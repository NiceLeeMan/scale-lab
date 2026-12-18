package io.github.niceleeman.scalelab.board.attachment.application;


import io.github.niceleeman.scalelab.board.attachment.api.dto.UploadCompletedResponse;
import io.github.niceleeman.scalelab.board.attachment.api.dto.UploadPrepareRequest;
import io.github.niceleeman.scalelab.board.attachment.api.dto.UploadPreparedResponse;
import io.github.niceleeman.scalelab.board.attachment.application.validator.FileFormatValidator;
import io.github.niceleeman.scalelab.board.attachment.application.validator.UploadedFileValidator;
import io.github.niceleeman.scalelab.board.attachment.infra.persist.entity.UploadRequest;
import io.github.niceleeman.scalelab.board.attachment.infra.persist.repository.UploadRequestRepository;
import io.github.niceleeman.scalelab.board.attachment.infra.storage.S3StorageClient;
import jakarta.transaction.Transactional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.PutObjectPresignRequest;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

@Service
public class AttachmentUploadService {

    private final UploadRequestRepository uploadRequestRepository;
    private final UploadCompletionWriter uploadCompletionWriter;
    private final FileMetaDataValidator fileMetaDataValidator;
    private final UploadedFileValidator fileValidator;
    private final String bucket;
    private final S3Presigner s3Presigner;
    private final long uploadUrlValiditySeconds;
    private final List<FileFormatValidator> fileFormatValidators;

    private static final long UPLOAD_COMPLETE_LIMIT_MINUTES = 15L;
    private final S3StorageClient s3StorageClient;

    public AttachmentUploadService(
            UploadRequestRepository uploadRequestRepository, UploadCompletionWriter uploadCompletionWriter,
            FileMetaDataValidator fileMetaDataValidator, UploadedFileValidator fileValidator,
            @Value("${storage.s3.bucket}") String bucket, S3Presigner s3Presigner,
            @Value("${storage.s3.upload-url-validity-seconds}") long uploadUrlValiditySeconds, List<FileFormatValidator> fileFormatValidators,
            S3StorageClient s3StorageClient) {
        this.uploadRequestRepository = uploadRequestRepository;
        this.uploadCompletionWriter = uploadCompletionWriter;
        this.fileMetaDataValidator = fileMetaDataValidator;
        this.fileValidator = fileValidator;
        this.bucket = bucket;
        this.s3Presigner = s3Presigner;
        this.uploadUrlValiditySeconds = uploadUrlValiditySeconds;
        this.fileFormatValidators = fileFormatValidators;
        this.s3StorageClient = s3StorageClient;
    }
    // =============================== 파일 업로드 준비 관련 로직 ===============================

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

    // =============================== 파일 업로드 확인 로직 ===============================

    public UploadCompletedResponse completeUpload(Long userId, Long uploadRequestId) {
        validateUploadForCompletion(userId, uploadRequestId);
        return uploadCompletionWriter.markCompletedAndRegisterAttachment(uploadRequestId);
    }


    //이놈 위치도 서비스레이어엤는것은 부적합해보임.
    private void validateUploadForCompletion(Long userId, Long uploadRequestId) {

        // 1.업로드 요청 검증
        UploadRequest uploadRequest = getUploadRequestForCompletion(userId, uploadRequestId);
        uploadRequest.validateForCompletion(userId, OffsetDateTime.now());

        // 2.S3에 저장된 파일의 메타데이터 검증
        fileValidator.validateCommon(uploadRequest);

        // 3.확장자에 해당하는 검증기 선택
        String filename = uploadRequest.getOriginalFilename();
        String extension = filename.substring(filename.lastIndexOf('.') + 1)
                .toLowerCase(Locale.ROOT);

        FileFormatValidator validator = findFormatValidator(extension);

        // 4. S3 원본의 파일 형식 검증
        try (InputStream inputStream = s3StorageClient.getObjectContent(uploadRequest.getStorageKey())) {
            validator.validate(inputStream, uploadRequest.getDeclaredContentType());
        } catch (IOException e) {
            throw new UncheckedIOException("S3 원본 스트림을 닫지 못했습니다.", e);
        }
    }


    //----------------------------HELPER----------------------------
    //이런 헬퍼메소드도 최소화 시키고싶음
    private FileFormatValidator findFormatValidator(String extension) {
        for (FileFormatValidator validator : fileFormatValidators) {
            if (validator.supports(extension)) {
                return validator;
            }
        }

        throw new IllegalArgumentException(
                "완료 확인을 지원하지 않는 파일 확장자입니다: " + extension
        );
    }

    private UploadRequest getUploadRequestForCompletion(
            Long userId, Long uploadRequestId) {

        UploadRequest uploadRequest = uploadRequestRepository.findById(uploadRequestId)
                .orElseThrow(() ->
                        new IllegalArgumentException("업로드 요청이 존재하지 않습니다."));

        if (!uploadRequest.getUserId().equals(userId)) {
            throw new IllegalArgumentException("업로드 요청의 소유자가 아닙니다.");
        }

        return uploadRequest;
    }

}
