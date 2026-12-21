package com.archreview.request;

import com.archreview.common.PageResponse;
import com.archreview.request.RequestDtos.AssignRequest;
import com.archreview.request.RequestDtos.CommentForm;
import com.archreview.request.RequestDtos.CommentView;
import com.archreview.request.RequestDtos.Detail;
import com.archreview.request.RequestDtos.RequestForm;
import com.archreview.request.RequestDtos.Summary;
import com.archreview.request.RequestDtos.TransitionRequest;
import com.archreview.review.RiskLevel;
import com.archreview.user.CurrentUser;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Set;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/requests")
public class RequestController {
    private static final Set<String> SORTABLE = Set.of("updatedAt", "createdAt", "submittedAt", "riskScore", "title");

    private final RequestService service;
    private final CurrentUser currentUser;

    public RequestController(RequestService service, CurrentUser currentUser) {
        this.service = service;
        this.currentUser = currentUser;
    }

    @GetMapping
    public PageResponse<Summary> search(@RequestParam(required = false) List<RequestStatus> status,
                                        @RequestParam(required = false) List<RiskLevel> risk,
                                        @RequestParam(required = false) String q,
                                        @RequestParam(defaultValue = "false") boolean mine,
                                        @RequestParam(defaultValue = "false") boolean assignedToMe,
                                        @RequestParam(defaultValue = "0") int page,
                                        @RequestParam(defaultValue = "20") int size,
                                        @RequestParam(defaultValue = "updatedAt") String sort,
                                        @RequestParam(defaultValue = "desc") String dir) {
        String sortField = SORTABLE.contains(sort) ? sort : "updatedAt";
        Sort.Direction direction = "asc".equalsIgnoreCase(dir) ? Sort.Direction.ASC : Sort.Direction.DESC;
        PageRequest pageable = PageRequest.of(Math.max(page, 0), Math.clamp(size, 1, 100),
                Sort.by(new Sort.Order(direction, sortField).nullsLast(), Sort.Order.desc("id")));
        var filter = new RequestSpecifications.Filter(status, risk, q, mine, assignedToMe);
        return service.search(filter, pageable, currentUser.get());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Detail create(@Valid @RequestBody RequestForm form) {
        return service.create(form, currentUser.get());
    }

    @GetMapping("/{id}")
    public Detail get(@PathVariable Long id) {
        return service.get(id, currentUser.get());
    }

    @PutMapping("/{id}")
    public Detail update(@PathVariable Long id, @Valid @RequestBody RequestForm form) {
        return service.update(id, form, currentUser.get());
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        service.delete(id, currentUser.get());
    }

    @PostMapping("/{id}/transitions")
    public Detail transition(@PathVariable Long id, @Valid @RequestBody TransitionRequest t) {
        return service.transition(id, t, currentUser.get());
    }

    @PostMapping("/{id}/assign")
    public Detail assign(@PathVariable Long id, @Valid @RequestBody AssignRequest a) {
        return service.assign(id, a.reviewerId(), currentUser.get());
    }

    @PostMapping("/{id}/comments")
    @ResponseStatus(HttpStatus.CREATED)
    public CommentView comment(@PathVariable Long id, @Valid @RequestBody CommentForm form) {
        return service.comment(id, form.body(), currentUser.get());
    }
}
