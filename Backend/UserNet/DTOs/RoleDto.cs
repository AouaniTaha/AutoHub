using System.ComponentModel.DataAnnotations;

namespace UserNet.DTOs;

public class RoleDto
{
    public long Id { get; set; }

    [Required(ErrorMessage = "Role name is required")]
    [MaxLength(50, ErrorMessage = "Role name cannot exceed 50 characters")]
    public string Name { get; set; } = string.Empty;

    [MaxLength(500, ErrorMessage = "Description cannot exceed 500 characters")]
    public string? Description { get; set; }
}
