namespace UserNet.DTOs.SpringServices;

public class ListingPageDto
{
    public List<ListingDto> Content { get; set; } = new();
    public int Number { get; set; }
    public int Size { get; set; }
    public long TotalElements { get; set; }
    public int TotalPages { get; set; }
}
