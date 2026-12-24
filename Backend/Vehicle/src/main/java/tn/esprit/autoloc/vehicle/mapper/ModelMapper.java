package tn.esprit.autoloc.vehicle.mapper;

import org.springframework.stereotype.Component;
import tn.esprit.autoloc.vehicle.dto.ModelDto;
import tn.esprit.autoloc.vehicle.entity.Model;

@Component
public class ModelMapper {

    public ModelDto toDto(Model model) {
        if (model == null) {
            return null;
        }
        ModelDto dto = new ModelDto();
        dto.setId(model.getId());
        dto.setName(model.getName());
        dto.setYear(model.getYear());
        dto.setFuelType(model.getFuelType());
        dto.setTransmission(model.getTransmission());
        dto.setEngineCapacity(model.getEngineCapacity());
        if (model.getBrand() != null) {
            dto.setBrandId(model.getBrand().getId());
        }
        return dto;
    }

    public Model toEntity(ModelDto dto) {
        if (dto == null) {
            return null;
        }
        Model model = new Model();
        model.setName(dto.getName());
        model.setYear(dto.getYear());
        model.setFuelType(dto.getFuelType());
        model.setTransmission(dto.getTransmission());
        model.setEngineCapacity(dto.getEngineCapacity());
        return model;
    }

    public void updateEntityFromDto(ModelDto dto, Model model) {
        if (dto == null || model == null) {
            return;
        }
        model.setName(dto.getName());
        model.setYear(dto.getYear());
        model.setFuelType(dto.getFuelType());
        model.setTransmission(dto.getTransmission());
        model.setEngineCapacity(dto.getEngineCapacity());
    }
}
