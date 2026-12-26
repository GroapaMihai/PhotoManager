package org.bitwise.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Objects;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class PhotoDuplicateKey {

    private String dateTakenString;

    private double size;

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        PhotoDuplicateKey that = (PhotoDuplicateKey) o;
        return Double.compare(size, that.size) == 0 && Objects.equals(dateTakenString, that.dateTakenString);
    }

    @Override
    public int hashCode() {
        return Objects.hash(dateTakenString, size);
    }
}
