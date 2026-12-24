using System.Net;

namespace UserNet.Exceptions;

public class RemoteServiceException : Exception
{
    public RemoteServiceException(string serviceName, HttpStatusCode statusCode)
        : base($"The {serviceName} service returned HTTP {(int)statusCode}.")
    {
        ServiceName = serviceName;
        StatusCode = statusCode;
    }

    public string ServiceName { get; }
    public HttpStatusCode StatusCode { get; }
}
