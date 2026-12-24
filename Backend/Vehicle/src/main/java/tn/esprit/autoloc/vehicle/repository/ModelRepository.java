package tn.esprit.autoloc.vehicle.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import tn.esprit.autoloc.vehicle.entity.Model;

import java.util.List;
import java.util.Optional;

@Repository
public interface ModelRepository extends JpaRepository<Model, Long> {
    List<Model> findByBrandId(Long brandId);
    Optional<Model> findByNameAndBrandId(String name, Long brandId);
    boolean existsByNameAndBrandId(String name, Long brandId);
}
