package com.archreview.solution;

import com.archreview.request.DataClassification;
import com.archreview.request.Intake;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/solutions")
public class SolutionController {
    private final SolutionService service;

    public SolutionController(SolutionService service) {
        this.service = service;
    }

    @GetMapping
    public List<SolutionDtos.Summary> list(@RequestParam(required = false) String q,
                                           @RequestParam(required = false) List<Intake.ProductType> productType,
                                           @RequestParam(required = false) List<DataClassification> data,
                                           @RequestParam(required = false) Boolean usesAi) {
        return service.list(new SolutionService.Filter(q, productType, data, usesAi));
    }

    @GetMapping("/{id}")
    public SolutionDtos.Detail get(@PathVariable Long id) {
        return service.get(id);
    }
}
