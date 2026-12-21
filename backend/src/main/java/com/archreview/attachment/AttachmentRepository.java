package com.archreview.attachment;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface AttachmentRepository extends JpaRepository<Attachment, Long> {
    @Query("""
            select new com.archreview.attachment.AttachmentInfo(a.id, a.filename, a.contentType, a.sizeBytes,
                   a.uploadedBy.displayName, a.uploadedAt)
            from Attachment a where a.request.id = :requestId order by a.uploadedAt, a.id""")
    List<AttachmentInfo> listInfo(Long requestId);

    long countByRequestId(Long requestId);
}
