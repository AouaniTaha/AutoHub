package tn.esprit.autoloc.vehicle.service;

import tn.esprit.autoloc.vehicle.dto.ModelDto;

import java.util.List;

public interface ModelService {
    ModelDto create(ModelDto modelDto);
    ModelDto update(Long id, ModelDto modelDto);
    ModelDto findById(Long id);
    List<ModelDto> findAll();
    List<ModelDto> findByBrandId(Long brandId);
    void delete(Long id);
}
