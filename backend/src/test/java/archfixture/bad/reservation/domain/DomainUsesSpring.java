package archfixture.bad.reservation.domain;

import org.springframework.util.StringUtils;

public class DomainUsesSpring {
    boolean blank(String s) {
        return !StringUtils.hasText(s);
    }
}
