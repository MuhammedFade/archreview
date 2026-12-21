package com.archreview.attachment;

import java.time.Instant;

/** Attachment metadata without the file bytes, so listing attachments never loads the files. */
public record AttachmentInfo(Long id, String filename, String contentType, long sizeBytes,
                             String uploadedBy, Instant uploadedAt) {}
