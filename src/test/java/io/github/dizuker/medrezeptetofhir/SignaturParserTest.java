package io.github.dizuker.medrezeptetofhir;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class SignaturParserTest {
  @ParameterizedTest
  @CsvSource(
      delimiter = '|',
      textBlock =
          """
          1-0-1                                | [MORN, EVE]
          1-0-1-0                              | [MORN, EVE]
          0-0-0-1                              | [NIGHT]
          2 - 0 – 2                            | [MORN, EVE]
          1/2-0-1/2-0                          | [MORN, EVE]
          0,5-0-0                              | [MORN]
          10-0-8                               | [MORN, EVE]
          200 mg-0-200 mg-0                    | [MORN, EVE]
          1,5 ml-1,5 ml-1,5 ml-1,5 ml          | [MORN, NOON, EVE, NIGHT]
          2.000 (I.E.)-0-0-0, Fr               | [MORN]
          1-0-0 für 10 Tage                    | [MORN]
          1-0-0-0, bis 03.10.2026 um 07:59 Uhr | [MORN]
          960 mg-0-0-0, Mo, Mi, Fr             | [MORN]
          0,5mg-0-0,5                          | [MORN, EVE]
          0,1-0,15-0,15/Tag                    | [MORN, NOON, EVE]
          0-0-1 °-1                            | [EVE, NIGHT]
          500-0-500 mg                         | [MORN, EVE]
          1000-500-1000mg/d                    | [MORN, NOON, EVE]
          1-0-0/d                              | [MORN]
          875/125 mg-0-875/125 mg-0            | [MORN, EVE]
          10 °-0-10 °-0                        | [MORN, EVE]
          1 1/2-0-1 1/2-0                      | [MORN, EVE]
          1/2Tbl. - 0 - 1/2 Tbl.               | [MORN, EVE]
          1-0-0 1/2 h vor dem Essen            | [MORN]
          0-0-30.000.000 E-0                   | [EVE]
          """)
  void parseTimesOfDay_withSchema_shouldReturnTimesWithDose(String signatur, String expected) {
    assertThat(SignaturParser.parseTimesOfDay(signatur)).hasToString(expected);
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "",
        "dj",
        "1x tgl.",
        "1-0",
        "0-0-0-0",
        "1-0-1-0-1",
        "1-0-0-0 PAUSE",
        "bei Bedarf 1-0-1",
        "1-0-1 bei Bedarf",
        "1-0-1 b.B.",
        "40mg 1-0-0",
        "15-12-2026",
        "15-12-2026 um 08:00",
        "15 mg um 08:00,14:00,20:00,23:30",
      })
  void parseTimesOfDay_withAnythingElse_shouldReturnEmpty(String signatur) {
    assertThat(SignaturParser.parseTimesOfDay(signatur)).isEmpty();
  }
}
