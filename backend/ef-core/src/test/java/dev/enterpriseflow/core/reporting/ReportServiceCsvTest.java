package dev.enterpriseflow.core.reporting;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ReportServiceCsvTest {

    @Test
    void neutralisesSpreadsheetFormulas() {
        assertThat(ReportService.csv("=HYPERLINK(\"http://evil\")")).startsWith("\"'=");
        assertThat(ReportService.csv("+1+1")).isEqualTo("\"'+1+1\"");
    }

    @Test
    void quotesCommasAndQuotes() {
        assertThat(ReportService.csv("a,b")).isEqualTo("\"a,b\"");
        assertThat(ReportService.csv("say \"hi\"")).isEqualTo("\"say \"\"hi\"\"\"");
        assertThat(ReportService.csv(null)).isEmpty();
        assertThat(ReportService.csv("plain")).isEqualTo("plain");
    }
}
