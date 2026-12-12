package br.com.ecogestor.ui;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

class UiFormatTest {
    @Test
    void leMoedaBrasileiraSemConfundirMilharesComCentavos() {
        assertEquals(0, new BigDecimal("2500").compareTo(Ui.decimal("2.500")));
        assertEquals(0, new BigDecimal("2500.50").compareTo(Ui.decimal("R$ 2.500,50")));
        assertEquals(0, new BigDecimal("12.50").compareTo(Ui.decimal("12,50")));
        assertEquals(0, new BigDecimal("12.50").compareTo(Ui.decimal("12.50")));
        assertEquals(0, new BigDecimal("1000000.01").compareTo(Ui.decimal("1.000.000,01")));
    }

    @Test
    void recusaSeparadoresIncorretosEPrecisaoMaiorQueCentavos() {
        for (String value :
                new String[] {"1.2.3", "2,500.00", "3,456", "12.3456", "NaN", "1e4", ""})
            assertThrows(IllegalArgumentException.class, () -> Ui.decimal(value));
    }
}
