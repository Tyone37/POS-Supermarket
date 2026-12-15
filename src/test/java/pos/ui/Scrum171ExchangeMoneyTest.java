package pos.ui;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class Scrum171ExchangeMoneyTest {
    @ParameterizedTest(name = "{0} displays {1}, submits {2}")
    @CsvSource({"1,1,1", "999,999,999", "1000,1.000,1000", "20000,20.000,20000",
            "200000,200.000,200000", "2000000,2.000.000,2000000", "00020000,20.000,20000",
            "20.000,20.000,20000", "' 20.000 ',20.000,20000", "'0,01','0,01',0.01",
            "'20.000,50','20.000,50',20000.50", "'20.000,5','20.000,5',20000.50",
            "'20.000,00','20.000,00',20000.00", "'1.234.567,89','1.234.567,89',1234567.89",
            "9.999.999.999.999.999,9.999.999.999.999.999,9999999999999999",
            "'9.999.999.999.999.999,99','9.999.999.999.999.999,99',9999999999999999.99"})
    void formatsAndSubmitsExactValues(String raw, String display, String submitted) throws Exception {
        JavascriptUnit.run("scrum171", "valid", raw, display, submitted);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", " ", "-20", "+20", "20abc", "20.00", "2.00.000", "20,001", "20,,50",
            "1e6", "NaN", "Infinity", "20 000", "20.000đ", "10.000.000.000.000.000",
            "99999999999999999999999999999999999999999"})
    void rejectsInvalidOrOutOfRangeValues(String raw) throws Exception {
        JavascriptUnit.run("scrum171", "invalid", raw);
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "000", "0,00"})
    void rejectsZeroEvenWhenItCanBeParsed(String raw) throws Exception {
        JavascriptUnit.run("scrum171", "zero", raw);
    }

    @ParameterizedTest
    @CsvSource({"'20.000,00',20.000,20000", "'20.000,0',20.000,20000",
            "'20.000,50','20.000,50',20000.50", "'0,01','0,01',0.01"})
    void blurRemovesOnlyZeroFraction(String raw, String display, String submitted) throws Exception {
        JavascriptUnit.run("scrum171", "blur", raw, display, submitted);
    }

    @ParameterizedTest
    @CsvSource({"20.0000,0,insertText,200.000,200000", "200.00,'',deleteContentBackward,20.000,20000",
            "20.00,'',deleteContentForward,2.000,2000", "'20.000,05',5,insertText,'20.000,05',20000.05"})
    void editingDoesNotChangeTheMeaningOfGrouping(String raw, String data, String type,
                                                  String display, String submitted) throws Exception {
        JavascriptUnit.run("scrum171", "edit", raw, data, type, display, submitted);
    }

    @ParameterizedTest
    @ValueSource(strings = {"typing-whole", "typing-fraction", "error-recovery"})
    void handlesASequenceOfUserEdits(String scenario) throws Exception {
        JavascriptUnit.run("scrum171", scenario);
    }
}
