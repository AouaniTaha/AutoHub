using UserNet.Entities;

namespace UserNet.Repositories;

public interface IAuditLogRepository
{
    Task<AuditLog?> GetByIdAsync(long id);
    Task<IEnumerable<AuditLog>> GetAllAsync();
    Task<IEnumerable<AuditLog>> GetByEventTypeAsync(string eventType);
    Task<IEnumerable<AuditLog>> GetByUserIdAsync(string userId);
    Task<IEnumerable<AuditLog>> GetBySourceServiceAsync(string sourceService);
    Task<IEnumerable<AuditLog>> GetByDateRangeAsync(DateTime start, DateTime end);
    Task<AuditLog> AddAsync(AuditLog auditLog);
    Task<AuditLog> UpdateAsync(AuditLog auditLog);
    Task DeleteAsync(long id);
}
