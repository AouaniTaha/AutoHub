using UserNet.DTOs;

namespace UserNet.Services;

public interface IRoleService
{
    Task<RoleDto> CreateAsync(RoleDto roleDto);
    Task<RoleDto> UpdateAsync(long id, RoleDto roleDto);
    Task<RoleDto?> GetByIdAsync(long id);
    Task<IEnumerable<RoleDto>> GetAllAsync();
    Task DeleteAsync(long id);
}
