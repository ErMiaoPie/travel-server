package ermiao.travelserver.common;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class TokenEstimatorTest {

    @Test
    void estimate_nullOrBlank_returnsZero() {
        assertThat(TokenEstimator.estimate(null)).isZero();
        assertThat(TokenEstimator.estimate("   \n\t")).isZero();
    }

    @Test
    void estimate_cjkCharsCountAsOneTokenEach() {
        assertThat(TokenEstimator.estimate("杭州三日游")).isEqualTo(5);
    }

    @Test
    void estimate_nonCjkCharsRoundedByFour() {
        assertThat(TokenEstimator.estimate("abcd")).isEqualTo(1);
        assertThat(TokenEstimator.estimate("abcde")).isEqualTo(2);
    }

    @Test
    void estimate_mixedText() {
        // "杭州" = 2 tokens，whitespace 忽略，"hello" 5 chars -> ceil(5/4) = 2
        assertThat(TokenEstimator.estimate("杭州 hello")).isEqualTo(4);
    }
}
