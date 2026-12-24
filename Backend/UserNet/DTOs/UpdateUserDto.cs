using System.ComponentModel.DataAnnotations;

namespace UserNet.DTOs;

public class UpdateUserDto
{
    [Required(ErrorMessage = "First name is required")]
    [MaxLength(100, ErrorMessage = "First name cannot exceed 100 characters")]
    public string FirstName { get; set; } = string.Empty;

    [Required(ErrorMessage = "Last name is required")]
    [MaxLength(100, ErrorMessage = "Last name cannot exceed 100 characters")]
    public string LastName { get; set; } = string.Empty;

    [Phone(ErrorMessage = "Invalid phone number format")]
    [MaxLength(20, ErrorMessage = "Phone number cannot exceed 20 characters")]
    public string? PhoneNumber { get; set; }

    [MaxLength(20, ErrorMessage = "Status cannot exceed 20 characters")]
    public string? Status { get; set; }

    [Required(ErrorMessage = "Role ID is required")]
    public long RoleId { get; set; }
}
