package pos.ui;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class Scrum170CatalogRefreshTest {
    @ParameterizedTest(name = "{0}: new price {1}")
    @CsvSource({"focus,200000", "focus,350000", "visibility,200000.50", "cart,2000000", "timer,9999999999999999.99"})
    void rendersTheLatestPriceOnEachRefreshTrigger(String trigger, String price) throws Exception {
        JavascriptUnit.run("scrum170", "refresh", trigger, price);
    }

    @ParameterizedTest(name = "preserve query {0}, category {1}, page {2}")
    @CsvSource({"sandwich,'',2", "sữa tươi,3,0", "SP016,12,5", "'',7,1", "gạo & đậu,9,2"})
    void preservesCurrentSearchCategoryAndPage(String query, String category, String page) throws Exception {
        JavascriptUnit.run("scrum170", "filters", query, category, page);
    }

    @ParameterizedTest
    @ValueSource(strings = {"hidden", "cart-busy", "query-edit", "category-edit", "overlap",
            "http-error", "network-error", "missing-results", "login-redirect", "stale-response", "restore-focus"})
    void handlesRefreshLifecycleAndFailures(String scenario) throws Exception {
        JavascriptUnit.run("scrum170", scenario);
    }

    @ParameterizedTest
    @ValueSource(strings = {"success", "recover"})
    void cartProcessingRequestsCatalogRefreshAfterReleasingTheBusyState(String scenario) throws Exception {
        JavascriptUnit.run("scrum170-cart", scenario);
    }
}
