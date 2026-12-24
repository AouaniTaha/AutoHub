package tn.esprit.autoloc.vehicle.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.autoloc.vehicle.dto.ModelDto;
import tn.esprit.autoloc.vehicle.entity.Brand;
import tn.esprit.autoloc.vehicle.entity.Model;
import tn.esprit.autoloc.vehicle.exception.ResourceNotFoundException;
import tn.esprit.autoloc.vehicle.exception.ResourceAlreadyExistsException;
import tn.esprit.autoloc.vehicle.mapper.ModelMapper;
import tn.esprit.autoloc.vehicle.repository.BrandRepository;
import tn.esprit.autoloc.vehicle.repository.ModelRepository;
import tn.esprit.autoloc.vehicle.service.ModelService;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional
public class ModelServiceImpl implements ModelService {

    private final ModelRepository modelRepository;
    private final BrandRepository brandRepository;
    private final ModelMapper modelMapper;

    @Override
    public ModelDto create(ModelDto modelDto) {
        Brand brand = brandRepository.findById(modelDto.getBrandId())
                .orElseThrow(() -> new ResourceNotFoundException("Brand not found with id: " + modelDto.getBrandId()));

        if (modelRepository.existsByNameAndBrandId(modelDto.getName(), modelDto.getBrandId())) {
            throw new ResourceAlreadyExistsException("Model with name '" + modelDto.getName() + "' already exists for this brand");
        }

        Model model = modelMapper.toEntity(modelDto);
        model.setBrand(brand);
        Model savedModel = modelRepository.save(model);
        return modelMapper.toDto(savedModel);
    }

    @Override
    public ModelDto update(Long id, ModelDto modelDto) {
        Model model = modelRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Model not found with id: " + id));

        Brand brand = brandRepository.findById(modelDto.getBrandId())
                .orElseThrow(() -> new ResourceNotFoundException("Brand not found with id: " + modelDto.getBrandId()));

        if ((!model.getName().equals(modelDto.getName()) || !model.getBrand().getId().equals(modelDto.getBrandId())) &&
            modelRepository.existsByNameAndBrandId(modelDto.getName(), modelDto.getBrandId())) {
            throw new ResourceAlreadyExistsException("Model with name '" + modelDto.getName() + "' already exists for this brand");
        }

        modelMapper.updateEntityFromDto(modelDto, model);
        model.setBrand(brand);
        Model updatedModel = modelRepository.save(model);
        return modelMapper.toDto(updatedModel);
    }

    @Override
    @Transactional(readOnly = true)
    public ModelDto findById(Long id) {
        Model model = modelRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Model not found with id: " + id));
        return modelMapper.toDto(model);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ModelDto> findAll() {
        return modelRepository.findAll().stream()
                .map(modelMapper::toDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<ModelDto> findByBrandId(Long brandId) {
        return modelRepository.findByBrandId(brandId).stream()
                .map(modelMapper::toDto)
                .collect(Collectors.toList());
    }

    @Override
    public void delete(Long id) {
        Model model = modelRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Model not found with id: " + id));
        modelRepository.delete(model);
    }
}
