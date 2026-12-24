using AutoMapper;
using UserNet.DTOs;
using UserNet.Entities;

namespace UserNet.Mappings;

public class MappingProfile : Profile
{
    public MappingProfile()
    {
        // User mappings
        CreateMap<User, UserDto>()
            .ForMember(dest => dest.Password, opt => opt.Ignore());
            
        CreateMap<CreateUserDto, User>()
            .ForMember(dest => dest.Id, opt => opt.Ignore())
            .ForMember(dest => dest.CreatedAt, opt => opt.Ignore())
            .ForMember(dest => dest.UpdatedAt, opt => opt.Ignore())
            .ForMember(dest => dest.Role, opt => opt.Ignore())
            .ForMember(dest => dest.Uuid, opt => opt.Ignore());
            
        CreateMap<UpdateUserDto, User>()
            .ForMember(dest => dest.Id, opt => opt.Ignore())
            .ForMember(dest => dest.Email, opt => opt.Ignore())
            .ForMember(dest => dest.Password, opt => opt.Ignore())
            .ForMember(dest => dest.CreatedAt, opt => opt.Ignore())
            .ForMember(dest => dest.Role, opt => opt.Ignore());

        // Role mappings
        CreateMap<Role, RoleDto>();
        CreateMap<RoleDto, Role>()
            .ForMember(dest => dest.Id, opt => opt.Ignore())
            .ForMember(dest => dest.CreatedAt, opt => opt.Ignore())
            .ForMember(dest => dest.Users, opt => opt.Ignore());
    }
}

public class AutoMapperAdapter : IMapper
{
    private readonly AutoMapper.IMapper _mapper;

    public AutoMapperAdapter(AutoMapper.IMapper mapper)
    {
        _mapper = mapper;
    }

    public UserDto MapToDto(User user) => _mapper.Map<UserDto>(user);
    public User MapToEntity(CreateUserDto createUserDto) => _mapper.Map<User>(createUserDto);
    public void UpdateEntityFromDto(UpdateUserDto updateUserDto, User user) => _mapper.Map(updateUserDto, user);
    public IEnumerable<UserDto> MapToDtoList(IEnumerable<User> users) => _mapper.Map<IEnumerable<UserDto>>(users);
    
    public RoleDto MapToDto(Role role) => _mapper.Map<RoleDto>(role);
    public Role MapToEntity(RoleDto roleDto) => _mapper.Map<Role>(roleDto);
    public void UpdateEntityFromDto(RoleDto roleDto, Role role) => _mapper.Map(roleDto, role);
    public IEnumerable<RoleDto> MapToDtoList(IEnumerable<Role> roles) => _mapper.Map<IEnumerable<RoleDto>>(roles);
}
