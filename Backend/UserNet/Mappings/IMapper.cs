using UserNet.DTOs;
using UserNet.Entities;

namespace UserNet.Mappings;

public interface IMapper
{
    UserDto MapToDto(User user);
    User MapToEntity(CreateUserDto createUserDto);
    void UpdateEntityFromDto(UpdateUserDto updateUserDto, User user);
    IEnumerable<UserDto> MapToDtoList(IEnumerable<User> users);
    
    RoleDto MapToDto(Role role);
    Role MapToEntity(RoleDto roleDto);
    void UpdateEntityFromDto(RoleDto roleDto, Role role);
    IEnumerable<RoleDto> MapToDtoList(IEnumerable<Role> roles);
}
