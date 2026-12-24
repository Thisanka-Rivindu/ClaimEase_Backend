package lk.acpt.clamEase_Backend.dto.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lk.acpt.clamEase_Backend.entity.enums.VehicleType;
import lombok.Data;

@Data
public class VehicleRequestDto {

    /** Optional province, then letters and 4 digits (WP CAB-1234), or an older number (65-1234). */
    @NotBlank(message = "Enter the registration number")
    @Pattern(regexp = "(?i)\\s*(([a-z]{2}\\s+)?[a-z]{2,3}|\\d{2,3})-\\d{4}\\s*|\\s*",
            message = "Use a format like WP CAB-1234 or 65-1234")
    private String registrationNo;

    @NotBlank(message = "Enter the make")
    @Size(max = 50, message = "Make is too long")
    private String make;

    @NotBlank(message = "Enter the model")
    @Size(max = 50, message = "Model is too long")
    private String model;

    @NotNull(message = "Enter the year of manufacture")
    @Min(value = 1900, message = "Enter a valid year")
    private Integer year;

    @NotNull(message = "Choose the vehicle type")
    private VehicleType vehicleType;

    @NotBlank(message = "Enter the chassis number")
    @Size(max = 50, message = "Chassis number is too long")
    private String chassisNo;

    @NotBlank(message = "Enter the engine number")
    @Size(max = 50, message = "Engine number is too long")
    private String engineNo;
}
