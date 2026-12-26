package com.archreview.solution;

import com.archreview.common.NotFoundException;
import com.archreview.request.DataClassification;
import com.archreview.request.Intake;
import com.archreview.request.RequestStatus;
import com.archreview.request.ReviewRequest;
import com.archreview.request.ReviewRequestRepository;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** The catalog of approved solutions, open to everyone who is signed in. */
@Service
public class SolutionService {
    private final ReviewRequestRepository requests;

    public SolutionService(ReviewRequestRepository requests) {
        this.requests = requests;
    }

    public record Filter(String query, List<Intake.ProductType> productTypes, List<DataClassification> classifications,
                         Boolean usesAi) {}

    @Transactional(readOnly = true)
    public List<SolutionDtos.Summary> list(Filter f) {
        String q = f.query() == null || f.query().isBlank() ? null : f.query().trim().toLowerCase(Locale.ROOT);
        return requests.findByStatus(RequestStatus.APPROVED).stream()
                .filter(r -> q == null || contains(r.getTitle(), q) || contains(r.getVendor(), q) || contains(r.getPurpose(), q))
                .filter(r -> empty(f.productTypes()) || (r.getIntake() != null && f.productTypes().contains(r.getIntake().productType())))
                .filter(r -> empty(f.classifications()) || f.classifications().contains(r.getDataClassification()))
                .filter(r -> f.usesAi() == null
                        || Objects.equals(f.usesAi(), r.getIntake() == null ? null : r.getIntake().usesAi()))
                .sorted(Comparator.comparing(ReviewRequest::getDecidedAt, Comparator.nullsLast(Comparator.reverseOrder()))
                        .thenComparing(ReviewRequest::getId, Comparator.reverseOrder()))
                .map(SolutionDtos.Summary::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public SolutionDtos.Detail get(Long id) {
        return requests.findWithPeopleById(id)
                .filter(r -> r.getStatus() == RequestStatus.APPROVED)
                .map(SolutionDtos.Detail::from)
                .orElseThrow(() -> new NotFoundException("Approved solution not found"));
    }

    private static boolean contains(String s, String q) {
        return s != null && s.toLowerCase(Locale.ROOT).contains(q);
    }

    private static boolean empty(List<?> l) {
        return l == null || l.isEmpty();
    }
}
