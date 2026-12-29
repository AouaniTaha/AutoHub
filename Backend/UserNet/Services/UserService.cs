using UserNet.DTOs;
using UserNet.Entities;
using UserNet.Exceptions;
using UserNet.Mappings;
using UserNet.Repositories;

namespace UserNet.Services;

public class UserService : IUserService
{
    private readonly IUserRepository _userRepository;
    private readonly IRoleRepository _roleRepository;
    private readonly IMapper _mapper;

    public UserService(IUserRepository userRepository, IRoleRepository roleRepository, IMapper mapper)
    {
        _userRepository = userRepository;
        _roleRepository = roleRepository;
        _mapper = mapper;
    }

    public async Task<UserDto> CreateAsync(CreateUserDto createUserDto)
    {
        if (await _userRepository.ExistsByEmailAsync(createUserDto.Email))
        {
            throw new ResourceAlreadyExistsException($"User with email '{createUserDto.Email}' already exists");
        }

        var role = await _roleRepository.GetByIdAsync(createUserDto.RoleId);
        if (role == null)
        {
            throw new ResourceNotFoundException($"Role with ID '{createUserDto.RoleId}' not found");
        }

        var user = _mapper.MapToEntity(createUserDto);
        user.Role = role;
        user.CreatedAt = DateTime.UtcNow;
        user.Status = createUserDto.Status ?? "ACTIVE";

        var createdUser = await _userRepository.AddAsync(user);
        return _mapper.MapToDto(createdUser);
    }

    public async Task<UserDto> UpdateAsync(long id, UpdateUserDto updateUserDto)
    {
        var user = await _userRepository.GetByIdAsync(id);
        if (user == null)
        {
            throw new ResourceNotFoundException($"User with ID '{id}' not found");
        }

        var role = await _roleRepository.GetByIdAsync(updateUserDto.RoleId);
        if (role == null)
        {
            throw new ResourceNotFoundException($"Role with ID '{updateUserDto.RoleId}' not found");
        }

        _mapper.UpdateEntityFromDto(updateUserDto, user);
        user.Role = role;
        user.UpdatedAt = DateTime.UtcNow;

        var updatedUser = await _userRepository.UpdateAsync(user);
        return _mapper.MapToDto(updatedUser);
    }

    public async Task<UserDto?> GetByIdAsync(long id)
    {
        var user = await _userRepository.GetByIdAsync(id);
        return user != null ? _mapper.MapToDto(user) : null;
    }

    public async Task<UserDto?> GetByUuidAsync(string uuid)
    {
        var user = await _userRepository.GetByUuidAsync(uuid);
        return user != null ? _mapper.MapToDto(user) : null;
    }

    public async Task<UserDto?> GetByEmailAsync(string email)
    {
        var user = await _userRepository.GetByEmailAsync(email);
        return user != null ? _mapper.MapToDto(user) : null;
    }

    public async Task<IEnumerable<UserDto>> GetAllAsync()
    {
        var users = await _userRepository.GetAllAsync();
        return _mapper.MapToDtoList(users);
    }

    public async Task<IEnumerable<UserDto>> GetByRoleIdAsync(long roleId)
    {
        var users = await _userRepository.GetByRoleIdAsync(roleId);
        return _mapper.MapToDtoList(users);
    }

    public async Task DeleteAsync(long id)
    {
        var user = await _userRepository.GetByIdAsync(id);
        if (user == null)
        {
            throw new ResourceNotFoundException($"User with ID '{id}' not found");
        }
        await _userRepository.DeleteAsync(id);
    }
}
