package com.smartRoute.intergrations.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class HoursDTO {

    private Boolean open24h;
    private String from;
    private String to;
    private String text;


}