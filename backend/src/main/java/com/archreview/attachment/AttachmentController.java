package com.archreview.attachment;

import com.archreview.user.CurrentUser;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/requests/{requestId}/attachments")
public class AttachmentController {
    private final AttachmentService service;
    private final CurrentUser currentUser;

    public AttachmentController(AttachmentService service, CurrentUser currentUser) {
        this.service = service;
        this.currentUser = currentUser;
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public AttachmentInfo upload(@PathVariable Long requestId, @RequestParam("file") MultipartFile file) {
        return service.upload(requestId, file, currentUser.get());
    }

    /** Always served as a download, never rendered inline, so an uploaded file can't run in the app's origin. */
    @GetMapping("/{attachmentId}")
    public ResponseEntity<byte[]> download(@PathVariable Long requestId, @PathVariable Long attachmentId) {
        Attachment a = service.download(requestId, attachmentId, currentUser.get());
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(a.getContentType()))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(a.getFilename(), java.nio.charset.StandardCharsets.UTF_8)
                                .build().toString())
                .body(a.getData());
    }

    @DeleteMapping("/{attachmentId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long requestId, @PathVariable Long attachmentId) {
        service.delete(requestId, attachmentId, currentUser.get());
    }
}
