package dev.enterpriseflow.core.client;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.Set;
import java.util.stream.Collectors;

/** Stores a permission set as a comma-separated string, e.g. "INVOICE_SUBMIT,INVOICE_READ". */
@Converter
public class PermissionSetConverter implements AttributeConverter<Set<ClientPermission>, String> {

    @Override
    public String convertToDatabaseColumn(Set<ClientPermission> permissions) {
        return permissions == null ? "" : permissions.stream().map(Enum::name).sorted().collect(Collectors.joining(","));
    }

    @Override
    public Set<ClientPermission> convertToEntityAttribute(String value) {
        EnumSet<ClientPermission> set = EnumSet.noneOf(ClientPermission.class);
        if (value != null && !value.isBlank()) {
            Arrays.stream(value.split(",")).map(String::trim).filter(s -> !s.isEmpty())
                    .map(ClientPermission::valueOf).forEach(set::add);
        }
        return set;
    }
}
