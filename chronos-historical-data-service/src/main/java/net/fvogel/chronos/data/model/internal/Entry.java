package net.fvogel.chronos.data.model.internal;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

@Data
public class Entry {
    String elementId;

    Set<String> labels = new HashSet<>();

    Map<String, Object> attributes = new HashMap<>();

    @JsonProperty("_meta") // Named explicitly: Jackson 3 doesn't derive a property from the accessor {@code get_meta()}.
    MetaInfo _meta = new MetaInfo();

    @Override
    public boolean equals(Object o) {
        if (o == null || getClass() != o.getClass()) return false;
        Entry entry = (Entry) o;
        return Objects.equals(elementId, entry.elementId) && Objects.equals(attributes.get("key"), entry.attributes.get("key"));
    }

    @Override
    public int hashCode() {
        return Objects.hash(elementId, attributes);
    }
}
