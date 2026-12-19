package io.quietstack.sb4.rules;

import io.quietstack.sb4.model.Finding;
import io.quietstack.sb4.model.Severity;
import org.junit.jupiter.api.Test;

import java.util.List;

import static io.quietstack.sb4.rules.RuleTestKit.assertNone;
import static io.quietstack.sb4.rules.RuleTestKit.assertOnly;
import static io.quietstack.sb4.rules.RuleTestKit.lines;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SecurityRulesTest {

    private static final String LAMBDA_DSL = """
            package demo;
            import org.springframework.security.config.annotation.web.builders.HttpSecurity;
            import org.springframework.security.web.SecurityFilterChain;
            public class Sample {
                public SecurityFilterChain chain(HttpSecurity http) throws Exception {
                    http.authorizeHttpRequests(a -> a.requestMatchers("/public/**").permitAll().anyRequest().authenticated())
                        .csrf(csrf -> csrf.disable())
                        .httpBasic(Customizer.withDefaults());
                    return http.build();
                }
            }
            """;

    // ---------- SB4-017 ----------
    @Test
    void authorizeRequests_isP0InsideSecurityConfig() {
        String source = """
                package demo;
                import org.springframework.security.config.annotation.web.builders.HttpSecurity;
                public class Sample {
                    void configure(HttpSecurity http) throws Exception {
                        http.authorizeRequests().anyRequest().authenticated();
                    }
                }
                """;
        List<Finding> findings = RuleTestKit.java("SB4-017", source);
        assertOnly(findings, "SB4-017", 1);
        assertEquals(Severity.P0, findings.get(0).severity());
        assertEquals(5, findings.get(0).line());
    }

    @Test
    void authorizeHttpRequests_isNotFlagged() {
        assertNone(RuleTestKit.java("SB4-017", LAMBDA_DSL));
    }

    @Test
    void sameWordsOutsideSecurityContext_areNotFlagged() {
        String source = """
                package demo;
                public class Sample {
                    // and() is also a Hamcrest / MockMvc name
                    void check(org.hamcrest.Matcher<Integer> m) { m.and(null); }
                }
                """;
        assertNone(RuleTestKit.java("SB4-019", source));
    }

    // ---------- SB4-018 ----------
    @Test
    void antMatchersAndMvcMatchers_areFlagged() {
        String source = """
                package demo;
                import org.springframework.security.config.annotation.web.builders.HttpSecurity;
                public class Sample {
                    void configure(HttpSecurity http) throws Exception {
                        http.authorizeRequests().antMatchers("/a").permitAll().mvcMatchers("/b").authenticated();
                    }
                }
                """;
        List<Finding> findings = RuleTestKit.java("SB4-018", source);
        assertOnly(findings, "SB4-018", 2);
        assertTrue(findings.get(1).message().startsWith("mvcMatchers()"));
    }

    @Test
    void requestMatchers_isNotFlagged() {
        assertNone(RuleTestKit.java("SB4-018", LAMBDA_DSL));
    }

    // ---------- SB4-019 ----------
    @Test
    void andChaining_isFlaggedPerOccurrence() {
        String source = """
                package demo;
                import org.springframework.security.config.annotation.web.builders.HttpSecurity;
                public class Sample {
                    void configure(HttpSecurity http) throws Exception {
                        http.authorizeRequests().anyRequest().authenticated().and().formLogin().and().httpBasic();
                    }
                }
                """;
        List<Finding> findings = RuleTestKit.java("SB4-019", source);
        assertOnly(findings, "SB4-019", 2);
        assertEquals(List.of(5, 5), lines(findings));
    }

    @Test
    void lambdaDsl_hasNoAnd() {
        assertNone(RuleTestKit.java("SB4-019", LAMBDA_DSL));
    }

    // ---------- SB4-020 ----------
    @Test
    void webSecurityConfigurerAdapter_isFlaggedOnImportAndExtends() {
        String source = """
                package demo;
                import org.springframework.security.config.annotation.web.configuration.WebSecurityConfigurerAdapter;
                public class Sample extends WebSecurityConfigurerAdapter {}
                """;
        List<Finding> findings = RuleTestKit.java("SB4-020", source);
        assertOnly(findings, "SB4-020", 2);
        assertEquals(List.of(2, 3), lines(findings));
    }

    @Test
    void securityFilterChainBean_isNotFlagged() {
        assertNone(RuleTestKit.java("SB4-020", LAMBDA_DSL));
    }

    // ---------- SB4-021 ----------
    @Test
    void noArgConfigurerChaining_isFlagged() {
        String source = """
                package demo;
                import org.springframework.security.config.annotation.web.builders.HttpSecurity;
                public class Sample {
                    void configure(HttpSecurity http) throws Exception {
                        http.csrf().disable().formLogin().loginPage("/login").and().httpBasic();
                    }
                }
                """;
        List<Finding> findings = RuleTestKit.java("SB4-021", source);
        // csrf(). and formLogin(). are chained; the trailing httpBasic(); is not followed by a dot and stays unflagged
        assertOnly(findings, "SB4-021", 2);
        assertEquals(List.of(5, 5), lines(findings));
    }

    @Test
    void customizerOverloads_areNotFlagged() {
        assertNone(RuleTestKit.java("SB4-021", LAMBDA_DSL));
    }

    // ---------- SB4-022 ----------
    @Test
    void removedHelpers_areP0() {
        String source = """
                package demo;
                import org.springframework.security.config.annotation.web.builders.HttpSecurity;
                import org.springframework.security.core.userdetails.User;
                public class Sample {
                    void configure(HttpSecurity http) throws Exception {
                        http.csrf().ignoringAntMatchers("/webhooks/**");
                        User.withDefaultPasswordEncoder().username("a");
                    }
                }
                """;
        List<Finding> findings = RuleTestKit.java("SB4-022", source);
        assertOnly(findings, "SB4-022", 2);
        assertEquals(Severity.P0, findings.get(0).severity());
        assertTrue(findings.get(1).message().contains("PasswordEncoder bean"));
    }

    @Test
    void currentApi_isNotFlagged() {
        String source = """
                package demo;
                import org.springframework.security.crypto.password.PasswordEncoder;
                public class Sample {
                    PasswordEncoder encoder() { return null; }
                }
                """;
        assertNone(RuleTestKit.java("SB4-022", source));
    }

    // ---------- SB4-023 ----------
    @Test
    void deprecatedMatchers_areP1() {
        String source = """
                package demo;
                import org.springframework.security.web.util.matcher.AntPathRequestMatcher;
                import org.springframework.security.web.servlet.util.matcher.MvcRequestMatcher;
                public class Sample {
                    AntPathRequestMatcher a() { return new AntPathRequestMatcher("/x/**"); }
                    MvcRequestMatcher m() { return null; }
                }
                """;
        List<Finding> findings = RuleTestKit.java("SB4-023", source);
        // imports (2,3) + return types (5,6) + constructor (5) = 5
        assertOnly(findings, "SB4-023", 5);
        assertEquals(Severity.P1, findings.get(0).severity());
    }

    @Test
    void pathPatternRequestMatcher_isNotFlagged() {
        String source = """
                package demo;
                import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
                public class Sample {
                    PathPatternRequestMatcher m() { return PathPatternRequestMatcher.withDefaults().matcher("/x/**"); }
                }
                """;
        assertNone(RuleTestKit.java("SB4-023", source));
    }
}
