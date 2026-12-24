package tn.esprit.autoloc.vehicle.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.autoloc.vehicle.dto.BrandDto;
import tn.esprit.autoloc.vehicle.entity.Brand;
import tn.esprit.autoloc.vehicle.exception.ResourceNotFoundException;
import tn.esprit.autoloc.vehicle.exception.ResourceAlreadyExistsException;
import tn.esprit.autoloc.vehicle.mapper.BrandMapper;
import tn.esprit.autoloc.vehicle.repository.BrandRepository;
import tn.esprit.autoloc.vehicle.service.BrandService;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional
public class BrandServiceImpl implements BrandService {

    private final BrandRepository brandRepository;
    private final BrandMapper brandMapper;

    @Override
    public BrandDto create(BrandDto brandDto) {
        if (brandRepository.existsByName(brandDto.getName())) {
            throw new ResourceAlreadyExistsException("Brand with name '" + brandDto.getName() + "' already exists");
        }
        Brand brand = brandMapper.toEntity(brandDto);
        Brand savedBrand = brandRepository.save(brand);
        return brandMapper.toDto(savedBrand);
    }

    @Override
    public BrandDto update(Long id, BrandDto brandDto) {
        Brand brand = brandRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Brand not found with id: " + id));

        if (!brand.getName().equals(brandDto.getName()) && 
            brandRepository.existsByName(brandDto.getName())) {
            throw new ResourceAlreadyExistsException("Brand with name '" + brandDto.getName() + "' already exists");
        }

        brandMapper.updateEntityFromDto(brandDto, brand);
        Brand updatedBrand = brandRepository.save(brand);
        return brandMapper.toDto(updatedBrand);
    }

    @Override
    @Transactional(readOnly = true)
    public BrandDto findById(Long id) {
        Brand brand = brandRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Brand not found with id: " + id));
        return brandMapper.toDto(brand);
    }

    @Override
    @Transactional(readOnly = true)
    public List<BrandDto> findAll() {
        return brandRepository.findAll().stream()
                .map(brandMapper::toDto)
                .collect(Collectors.toList());
    }

    @Override
    public void delete(Long id) {
        Brand brand = brandRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Brand not found with id: " + id));
        brandRepository.delete(brand);
    }
}
