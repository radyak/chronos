package net.fvogel.chronos.data.model.internal;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

@Data
public class Relation {

    String elementId;

    String startElementId;

    String endElementId;

    String type;

    Map<String, Object> attributes = new HashMap<>();

    @JsonProperty("_meta") // Named explicitly: Jackson 3 doesn't derive a property from the accessor {@code get_meta()}.
    MetaInfo _meta = new MetaInfo();

    @Override
    public boolean equals(Object o) {
        if (o == null || getClass() != o.getClass()) return false;
        Relation relation = (Relation) o;
        return Objects.equals(elementId, relation.elementId) &&
                Objects.equals(startElementId, relation.startElementId) &&
                Objects.equals(endElementId, relation.endElementId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(elementId, startElementId, endElementId);
    }
}
