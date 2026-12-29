using UserNet.DTOs;

namespace UserNet.Services;

public interface IUserService
{
    Task<UserDto> CreateAsync(CreateUserDto createUserDto);
    Task<UserDto> UpdateAsync(long id, UpdateUserDto updateUserDto);
    Task<UserDto?> GetByIdAsync(long id);
    Task<UserDto?> GetByUuidAsync(string uuid);
    Task<UserDto?> GetByEmailAsync(string email);
    Task<IEnumerable<UserDto>> GetAllAsync();
    Task<IEnumerable<UserDto>> GetByRoleIdAsync(long roleId);
    Task DeleteAsync(long id);
}
