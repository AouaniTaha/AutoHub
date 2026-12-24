package tn.esprit.autoloc.garage.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.autoloc.garage.domain.GarageActivity;
import tn.esprit.autoloc.garage.repository.GarageActivityRepository;
import tn.esprit.autoloc.garage.web.dto.ActivitySummary;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class GarageActivityService {

    private final GarageActivityRepository repository;

    public GarageActivityService(GarageActivityRepository repository) {
        this.repository = repository;
    }

    public List<GarageActivity> history(UUID garageId) {
        return repository.findByGarageIdOrderByOccurredAtDesc(garageId);
    }

    public ActivitySummary summary(UUID garageId) {
        long completed = repository.countByGarageIdAndKind(garageId, GarageActivity.Kind.COMPLETED);
        long cancelled = repository.countByGarageIdAndKind(garageId, GarageActivity.Kind.CANCELLED);

        Map<String, Long> byService = new LinkedHashMap<>();
        repository.findByGarageIdOrderByOccurredAtDesc(garageId).stream()
                .filter(a -> a.getKind() == GarageActivity.Kind.COMPLETED)
                .map(GarageActivity::getServiceTypeCode)
                .filter(code -> code != null)
                .forEach(code -> byService.merge(code, 1L, Long::sum));

        long total = completed + cancelled;
        return new ActivitySummary(garageId.toString(), completed, cancelled, total,
                total == 0 ? 0.0 : Math.round((completed * 10000.0) / total) / 100.0,
                byService);
    }
}
