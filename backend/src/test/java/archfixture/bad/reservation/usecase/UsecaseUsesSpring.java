package archfixture.bad.reservation.usecase;

import org.springframework.util.StringUtils;

public class UsecaseUsesSpring {
    boolean blank(String s) {
        return !StringUtils.hasText(s);
    }
}
