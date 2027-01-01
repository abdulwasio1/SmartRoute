
package com.smartRoute.intergrations.dto;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class PakEvSyncResultDTO {

    private int fetched;
    private int inserted;
    private int updated;

    public PakEvSyncResultDTO() {
    }
}
