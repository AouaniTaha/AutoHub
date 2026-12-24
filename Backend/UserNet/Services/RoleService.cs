using UserNet.DTOs;
using UserNet.Entities;
using UserNet.Exceptions;
using UserNet.Mappings;
using UserNet.Repositories;

namespace UserNet.Services;

public class RoleService : IRoleService
{
    private readonly IRoleRepository _roleRepository;
    private readonly IMapper _mapper;

    public RoleService(IRoleRepository roleRepository, IMapper mapper)
    {
        _roleRepository = roleRepository;
        _mapper = mapper;
    }

    public async Task<RoleDto> CreateAsync(RoleDto roleDto)
    {
        if (await _roleRepository.ExistsByNameAsync(roleDto.Name))
        {
            throw new ResourceAlreadyExistsException($"Role with name '{roleDto.Name}' already exists");
        }

        var role = _mapper.MapToEntity(roleDto);
        role.CreatedAt = DateTime.UtcNow;

        var createdRole = await _roleRepository.AddAsync(role);
        return _mapper.MapToDto(createdRole);
    }

    public async Task<RoleDto> UpdateAsync(long id, RoleDto roleDto)
    {
        var role = await _roleRepository.GetByIdAsync(id);
        if (role == null)
        {
            throw new ResourceNotFoundException($"Role with ID '{id}' not found");
        }

        if (!role.Name.Equals(roleDto.Name) && await _roleRepository.ExistsByNameAsync(roleDto.Name))
        {
            throw new ResourceAlreadyExistsException($"Role with name '{roleDto.Name}' already exists");
        }

        _mapper.UpdateEntityFromDto(roleDto, role);

        var updatedRole = await _roleRepository.UpdateAsync(role);
        return _mapper.MapToDto(updatedRole);
    }

    public async Task<RoleDto?> GetByIdAsync(long id)
    {
        var role = await _roleRepository.GetByIdAsync(id);
        return role != null ? _mapper.MapToDto(role) : null;
    }

    public async Task<IEnumerable<RoleDto>> GetAllAsync()
    {
        var roles = await _roleRepository.GetAllAsync();
        return _mapper.MapToDtoList(roles);
    }

    public async Task DeleteAsync(long id)
    {
        var role = await _roleRepository.GetByIdAsync(id);
        if (role == null)
        {
            throw new ResourceNotFoundException($"Role with ID '{id}' not found");
        }
        await _roleRepository.DeleteAsync(id);
    }
}
