package io.github.niceleeman.scalelab.board.attachment.api.controller;


import io.github.niceleeman.scalelab.board.attachment.api.dto.UploadCompletedResponse;
import io.github.niceleeman.scalelab.board.attachment.api.dto.UploadPrepareRequest;
import io.github.niceleeman.scalelab.board.attachment.api.dto.UploadPreparedResponse;
import io.github.niceleeman.scalelab.board.attachment.application.AttachmentUploadService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.security.Principal;

@RestController
@RequestMapping("/api/files")
public class AttachmentUploadController {

    private final AttachmentUploadService attachmentUploadService;

    public AttachmentUploadController(AttachmentUploadService attachmentUploadService) {
        this.attachmentUploadService = attachmentUploadService;
    }

    @PostMapping("/upload-requsets")
    public ResponseEntity<UploadPreparedResponse> prepareUpload(
            @Valid @RequestBody UploadPrepareRequest request,
            Principal principal){

        Long userId = Long.valueOf(principal.getName());

        UploadPreparedResponse response =
                attachmentUploadService.prepareUpload(userId, request);

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(response);

    }

    @PostMapping("/upload-requests/{uploadRequestId}/complete")
    public ResponseEntity<UploadCompletedResponse> completeUpload(
            @PathVariable Long uploadRequestId,
            Principal principal) {

        Long userId = Long.valueOf(principal.getName());

        UploadCompletedResponse response = attachmentUploadService.completeUpload(userId, uploadRequestId);

        return ResponseEntity.ok(response);

    }

}
