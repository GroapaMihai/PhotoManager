package org.bitwise.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.bitwise.strategy.PhotoInfoStrategy;

import java.util.Date;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class PhotoInfo {

    private String filePath;

    private String deviceMake;

    private String deviceModel;

    private double size;

    private Date dateTaken;

    private PhotoInfoStrategy strategy;

    @Override
    public String toString() {
        return "PhotoInfo{" +
                "filePath='" + filePath + '\'' +
                ", deviceMake='" + deviceMake + '\'' +
                ", deviceModel='" + deviceModel + '\'' +
                ", size=" + String.format("%.2f MB", size) +
                ", dateTaken=" + dateTaken +
                ", strategy=" + strategy +
                '}';
    }
}
