package lk.acpt.clamEase_Backend.dto.response;

import lk.acpt.clamEase_Backend.entity.enums.VehicleType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class VehicleResponseDto {

    private Long id;
    private String registrationNo;
    private String make;
    private String model;
    private Integer year;
    private VehicleType vehicleType;
    private String chassisNo;
    private String engineNo;
}
