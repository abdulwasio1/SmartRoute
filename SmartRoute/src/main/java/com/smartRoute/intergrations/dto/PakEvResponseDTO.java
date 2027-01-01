
package com.smartRoute.intergrations.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
public class PakEvResponseDTO {

    private int total;
    private int limit;
    private int offset;
    private List<PakEvChargerDTO> data;


}
