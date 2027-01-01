package io.github.niceleeman.scalelab.board.attachment.application;

import io.github.niceleeman.scalelab.board.attachment.application.validator.FileMetaDataValidator;
import io.github.niceleeman.scalelab.board.attachment.application.validator.UploadedFileValidator;
import io.github.niceleeman.scalelab.board.attachment.domain.AttachmentErrorCode;
import io.github.niceleeman.scalelab.board.attachment.domain.AttachmentException;
import io.github.niceleeman.scalelab.board.attachment.domain.UploadRequestStatus;
import io.github.niceleeman.scalelab.board.attachment.infra.persist.entity.UploadRequest;
import io.github.niceleeman.scalelab.board.attachment.infra.persist.repository.AttachmentRepository;
import io.github.niceleeman.scalelab.board.attachment.infra.persist.repository.UploadRequestRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.test.util.ReflectionTestUtils;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

import java.time.OffsetDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class UploadCompletionTest {

    private final UploadRequestRepository repository = mock(UploadRequestRepository.class);
    private final UploadCompletionWriter writer = mock(UploadCompletionWriter.class);
    private final UploadedFileValidator validator = mock(UploadedFileValidator.class);
    private final AttachmentUploadService service = new AttachmentUploadService(repository, writer,
            mock(FileMetaDataValidator.class), validator, "test", mock(S3Presigner.class), 60L);

    @Test
    void rejectsMissingRequestBeforeFileValidation() {
        when(repository.findById(1L)).thenReturn(Optional.empty());

        AttachmentException exception = assertThrows(AttachmentException.class,
                () -> service.completeUpload(1L, 1L));

        assertEquals(AttachmentErrorCode.UPLOAD_REQUEST_NOT_FOUND, exception.getErrorCode());
        verifyNoInteractions(validator, writer);
    }

    @Test
    void rejectsMissingRequestAtCompletionWrite() {
        AttachmentRepository attachments = mock(AttachmentRepository.class);
        UploadCompletionWriter completionWriter = new UploadCompletionWriter(repository, attachments);
        when(repository.findById(1L)).thenReturn(Optional.empty());

        AttachmentException exception = assertThrows(AttachmentException.class,
                () -> completionWriter.markCompletedAndRegisterAttachment(1L));

        assertEquals(AttachmentErrorCode.UPLOAD_REQUEST_NOT_FOUND, exception.getErrorCode());
        verifyNoInteractions(attachments);
    }

    @ParameterizedTest
    @CsvSource({"UNUSABLE, 10", "PREPARED, 0", "PREPARED, -1"})
    void rejectsUnusableOrExpiredRequestBeforeFileValidation(UploadRequestStatus status, int minutes) {
        OffsetDateTime now = OffsetDateTime.now();
        UploadRequest request = new UploadRequest(1L, "test.png", 1024L, "image/png",
                "uploads/test", now.plusMinutes(5), now.plusMinutes(minutes));
        ReflectionTestUtils.setField(request, "status", status);
        when(repository.findById(1L)).thenReturn(Optional.of(request));

        AttachmentException exception = assertThrows(AttachmentException.class,
                () -> service.completeUpload(1L, 1L));

        assertEquals(AttachmentErrorCode.UPLOAD_REQUEST_NOT_COMPLETABLE, exception.getErrorCode());
        verifyNoInteractions(validator, writer);
        assertEquals(status, request.getStatus());
    }
}
