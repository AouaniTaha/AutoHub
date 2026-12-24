package tn.esprit.autoloc.vehicle.service;

import tn.esprit.autoloc.vehicle.dto.BrandDto;

import java.util.List;

public interface BrandService {
    BrandDto create(BrandDto brandDto);
    BrandDto update(Long id, BrandDto brandDto);
    BrandDto findById(Long id);
    List<BrandDto> findAll();
    void delete(Long id);
}
