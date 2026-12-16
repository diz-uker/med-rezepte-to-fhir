package io.github.dizuker.medrezeptetofhir;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import org.hl7.fhir.r4.model.Timing.EventTiming;

/**
 * Parses the times of day from a Signatur starting with a "Viererschema", i.e. the doses in the
 * morning, at noon, in the evening and, optionally, at night, e.g. {@code 1-0-1}, {@code
 * 1/2-0-1/2-0} or {@code 200 mg-0-200 mg-0, Mo, Mi, Fr}.
 */
final class SignaturParser {
  private static final List<EventTiming> TIMES_OF_DAY =
      List.of(EventTiming.MORN, EventTiming.NOON, EventTiming.EVE, EventTiming.NIGHT);

  // "°" and "~" are used for drops
  private static final String UNIT =
      "(?:mg|g|ml|µg|μg|mmol|cm|\\(?I\\.?\\s?E\\.?\\)?|E|Mio|°|~|Tropfen|Hub|Hübe|Tbl\\.?|Tabl\\.?)(?!\\p{L})";
  // e.g. "1 1/2", but not "0 1/2", as in "1-0-0 1/2 h vor dem Essen"
  private static final String FRACTION = "(?:[1-9]\\d?\\s)?\\d/\\d";
  private static final String DOSE =
      String.join(
          "|",
          // incl. thousands separators and the strengths of a combination, e.g. "875/125 mg"
          "(?:(?:" + FRACTION + "|\\d[\\d.,]*(?:/[\\d.,]*\\d)?)\\s*" + UNIT,
          FRACTION,
          // not just the start of a longer number, e.g. the "0" of "0,5"
          "\\d{1,4}(?:,\\d{1,2})?(?![\\d.]|,\\d))");
  private static final Pattern SCHEMA =
      Pattern.compile(
          // neither a paused medication nor one taken as needed has fixed times
          "(?!.*(?:\\bPAUSE\\b|bedarf|\\bb\\.\\s?b\\.))"
              // a date, e.g. "15-12-2026"
              + "(?!\\d{1,2}\\s*[-–]\\s*\\d{1,2}\\s*[-–]\\s*(?:19|20)\\d\\d(?!\\s*"
              + UNIT
              + "))"
              + "(?<doses>%1$s(?:\\s*[-–]\\s*%1$s){2,3})".formatted(DOSE)
              // anything may follow, except for another dose
              + "(?=$|\\s*[,;/](?!\\d)|\\s++[^-–])",
          Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE | Pattern.DOTALL);

  private SignaturParser() {}

  /**
   * Returns the times of day at which there is a dose, or an empty list if there are none, or the
   * Signatur doesn't start with a Viererschema.
   */
  static List<EventTiming> parseTimesOfDay(String signatur) {
    var schema = SCHEMA.matcher(signatur.strip());
    if (!schema.lookingAt()) {
      return List.of();
    }

    var times = new ArrayList<EventTiming>();
    var doses = schema.group("doses").split("[-–]", -1);
    for (int i = 0; i < doses.length; i++) {
      var isZero = doses[i].chars().noneMatch(c -> c >= '1' && c <= '9');
      if (!isZero) {
        times.add(TIMES_OF_DAY.get(i));
      }
    }
    return times;
  }
}
