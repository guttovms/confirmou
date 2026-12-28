package dev.podeenviar.order;

import jakarta.persistence.Embeddable;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

@Embeddable
public record OrderItem(@NotBlank @Size(max = 200) @PlainText String description, @Positive int quantity) {

}
