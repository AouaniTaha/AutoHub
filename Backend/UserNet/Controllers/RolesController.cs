using Microsoft.AspNetCore.Mvc;
using UserNet.DTOs;
using UserNet.Services;

namespace UserNet.Controllers;

[ApiController]
[Route("api/[controller]")]
public class RolesController : ControllerBase
{
    private readonly IRoleService _roleService;

    public RolesController(IRoleService roleService)
    {
        _roleService = roleService;
    }

    [HttpPost]
    public async Task<ActionResult<RoleDto>> Create([FromBody] RoleDto roleDto)
    {
        var role = await _roleService.CreateAsync(roleDto);
        return CreatedAtAction(nameof(GetById), new { id = role.Id }, role);
    }

    [HttpPut("{id}")]
    public async Task<ActionResult<RoleDto>> Update(long id, [FromBody] RoleDto roleDto)
    {
        var role = await _roleService.UpdateAsync(id, roleDto);
        return Ok(role);
    }

    [HttpGet("{id}")]
    public async Task<ActionResult<RoleDto>> GetById(long id)
    {
        var role = await _roleService.GetByIdAsync(id);
        if (role == null)
            return NotFound();
        return Ok(role);
    }

    [HttpGet]
    public async Task<ActionResult<IEnumerable<RoleDto>>> GetAll()
    {
        var roles = await _roleService.GetAllAsync();
        return Ok(roles);
    }

    [HttpDelete("{id}")]
    public async Task<ActionResult> Delete(long id)
    {
        await _roleService.DeleteAsync(id);
        return NoContent();
    }
}
