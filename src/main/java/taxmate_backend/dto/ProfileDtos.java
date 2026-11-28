package taxmate_backend.dto;
import jakarta.validation.constraints.*; import java.time.LocalDate;
public final class ProfileDtos {private ProfileDtos(){}
 public record ProfileRequest(@NotBlank @Size(max=120) String fullName,@Pattern(regexp="^[A-Za-z]{5}[0-9]{4}[A-Za-z]$",message="PAN must have format ABCDE1234F") String pan, @Past LocalDate dateOfBirth,@Size(max=40) String taxpayerType,@Size(max=50) String residentialStatus,@Size(max=80) String occupation,@Size(max=80) String incomeType,@Pattern(regexp="^$|^[0-9+ -]{7,20}$",message="Invalid phone") String phone){}
 public record ProfileResponse(String fullName,String pan,LocalDate dateOfBirth,String taxpayerType,String residentialStatus,String occupation,String incomeType,String phone){}
}
