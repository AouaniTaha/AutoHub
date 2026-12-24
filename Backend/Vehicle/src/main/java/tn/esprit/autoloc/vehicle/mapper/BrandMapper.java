package tn.esprit.autoloc.vehicle.mapper;

import org.springframework.stereotype.Component;
import tn.esprit.autoloc.vehicle.dto.BrandDto;
import tn.esprit.autoloc.vehicle.entity.Brand;

@Component
public class BrandMapper {

    public BrandDto toDto(Brand brand) {
        if (brand == null) {
            return null;
        }
        BrandDto dto = new BrandDto();
        dto.setId(brand.getId());
        dto.setName(brand.getName());
        dto.setCountry(brand.getCountry());
        dto.setDescription(brand.getDescription());
        return dto;
    }

    public Brand toEntity(BrandDto dto) {
        if (dto == null) {
            return null;
        }
        Brand brand = new Brand();
        brand.setName(dto.getName());
        brand.setCountry(dto.getCountry());
        brand.setDescription(dto.getDescription());
        return brand;
    }

    public void updateEntityFromDto(BrandDto dto, Brand brand) {
        if (dto == null || brand == null) {
            return;
        }
        brand.setName(dto.getName());
        brand.setCountry(dto.getCountry());
        brand.setDescription(dto.getDescription());
    }
}
