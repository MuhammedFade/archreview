package com.archreview.attachment;

import com.archreview.audit.AuditAction;
import com.archreview.audit.AuditService;
import com.archreview.common.BadRequestException;
import com.archreview.common.ForbiddenException;
import com.archreview.common.NotFoundException;
import com.archreview.request.RequestAccess;
import com.archreview.request.RequestEvents;
import com.archreview.request.ReviewRequest;
import com.archreview.user.AppUser;
import com.archreview.user.Role;
import java.io.IOException;
import java.util.Locale;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
public class AttachmentService {
    /**
     * Diagrams can be PDF, PNG or JPG only. The stored content type comes from this map, never
     * from the client, and the file's first bytes have to match it.
     */
    static final Map<String, String> ALLOWED_TYPES = Map.of(
            "pdf", "application/pdf",
            "png", "image/png",
            "jpg", "image/jpeg",
            "jpeg", "image/jpeg");

    static final String ALLOWED_MESSAGE = "Attach the diagram as a PDF, PNG or JPG file.";

    private static final Map<String, byte[]> SIGNATURES = Map.of(
            "application/pdf", "%PDF-".getBytes(java.nio.charset.StandardCharsets.US_ASCII),
            "image/png", new byte[] {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'},
            "image/jpeg", new byte[] {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF});

    private final AttachmentRepository attachments;
    private final RequestAccess access;
    private final AuditService audit;
    private final RequestEvents events;

    public AttachmentService(AttachmentRepository attachments, RequestAccess access, AuditService audit,
                             RequestEvents events) {
        this.attachments = attachments;
        this.access = access;
        this.audit = audit;
        this.events = events;
    }

    @Transactional
    public AttachmentInfo upload(Long requestId, MultipartFile file, AppUser actor) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("Choose a file to upload.");
        }
        try {
            return upload(requestId, file.getOriginalFilename(), file.getBytes(), actor);
        } catch (IOException e) {
            throw new BadRequestException("The file could not be read.");
        }
    }

    @Transactional
    public AttachmentInfo upload(Long requestId, String originalName, byte[] data, AppUser actor) {
        ReviewRequest r = access.load(requestId, actor);
        boolean ownerCanEdit = r.isOwnedBy(actor) && r.getStatus().isEditableBySubmitter();
        if (r.getStatus().isClosed() || !(ownerCanEdit || actor.isStaff())) {
            throw new ForbiddenException("You can't add files to this request right now.");
        }
        if (data.length == 0) {
            throw new BadRequestException("The file is empty.");
        }
        String name = cleanName(originalName);
        String type = contentTypeFor(name);
        checkContent(name, type, data);
        Attachment a = attachments.save(new Attachment(r, name, type, data, actor));
        audit.record(r, actor, AuditAction.ATTACHMENT_ADDED, name);
        events.changed(r, actor, "ATTACHMENT_ADDED");
        return new AttachmentInfo(a.getId(), a.getFilename(), a.getContentType(), a.getSizeBytes(),
                actor.getDisplayName(), a.getUploadedAt());
    }

    @Transactional(readOnly = true)
    public Attachment download(Long requestId, Long attachmentId, AppUser viewer) {
        access.load(requestId, viewer);
        Attachment a = attachments.findById(attachmentId).orElseThrow(() -> new NotFoundException("File not found"));
        if (!a.getRequest().getId().equals(requestId)) {
            throw new NotFoundException("File not found");
        }
        a.getData(); // load the bytes inside the transaction
        return a;
    }

    @Transactional
    public void delete(Long requestId, Long attachmentId, AppUser actor) {
        ReviewRequest r = access.load(requestId, actor);
        Attachment a = attachments.findById(attachmentId)
                .filter(x -> x.getRequest().getId().equals(requestId))
                .orElseThrow(() -> new NotFoundException("File not found"));
        boolean mine = a.getUploadedBy().getId().equals(actor.getId());
        if (r.getStatus().isClosed() || !(mine || actor.getRole() == Role.ADMIN)) {
            throw new ForbiddenException("You can't remove this file.");
        }
        attachments.delete(a);
        audit.record(r, actor, AuditAction.ATTACHMENT_REMOVED, a.getFilename());
        events.changed(r, actor, "ATTACHMENT_REMOVED");
    }

    static String cleanName(String original) {
        String name = original == null ? "" : original;
        name = name.replace('\\', '/');
        name = name.substring(name.lastIndexOf('/') + 1).replaceAll("[\\r\\n\"]", "").trim();
        if (name.isEmpty() || name.length() > 200) {
            throw new BadRequestException("The file name is missing or too long.");
        }
        return name;
    }

    static String contentTypeFor(String name) {
        int dot = name.lastIndexOf('.');
        String ext = dot < 0 ? "" : name.substring(dot + 1).toLowerCase(Locale.ROOT);
        String type = ALLOWED_TYPES.get(ext);
        if (type == null) {
            throw new BadRequestException(ALLOWED_MESSAGE);
        }
        return type;
    }

    /** Refuses a file whose content isn't what its name says, such as a Word file renamed to .pdf. */
    static void checkContent(String name, String type, byte[] data) {
        byte[] signature = SIGNATURES.get(type);
        if (data.length < signature.length
                || !java.util.Arrays.equals(data, 0, signature.length, signature, 0, signature.length)) {
            throw new BadRequestException(name + " isn't a real PDF, PNG or JPG file. Export the diagram in one "
                    + "of those formats and attach it again.");
        }
    }
}
