package br.com.ecogestor.model;

import java.math.BigDecimal;
import java.math.RoundingMode;

public final class CalculadoraDesconto {
    public CalculadoraDesconto() {}

    public static BigDecimal calcularDesconto(BigDecimal subtotal, BigDecimal percentual) {
        validar(subtotal, percentual);
        return subtotal.multiply(percentual)
                .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
    }

    public static BigDecimal aplicarDesconto(BigDecimal subtotal, BigDecimal percentual) {
        return subtotal.subtract(calcularDesconto(subtotal, percentual))
                .setScale(2, RoundingMode.HALF_UP);
    }

    private static void validar(BigDecimal subtotal, BigDecimal percentual) {
        if (subtotal == null
                || percentual == null
                || subtotal.signum() < 0
                || percentual.signum() < 0
                || percentual.compareTo(BigDecimal.valueOf(100)) > 0)
            throw new IllegalArgumentException("O desconto deve ficar entre 0 e 100%. ");
    }
}
