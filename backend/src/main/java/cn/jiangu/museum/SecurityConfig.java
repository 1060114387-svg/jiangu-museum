package cn.jiangu.museum;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.*;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.*;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.*;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.bind.annotation.*;

@Configuration
@EnableMethodSecurity
class SecurityConfig {
  @Bean
  PasswordEncoder encoder() {
    return new BCryptPasswordEncoder();
  }

  @Bean
  SecretKey key(@Value("${museum.secret}") String secret, Environment env) {
    byte[] bytes = secret.getBytes(StandardCharsets.UTF_8);
    if (bytes.length == 0 && env.matchesProfiles("demo")) {
      bytes = new byte[32];
      new java.security.SecureRandom().nextBytes(bytes);
    }
    if (bytes.length < 32) throw new IllegalStateException("JWT_SECRET 至少需要 32 字节");
    return new SecretKeySpec(bytes, "HmacSHA256");
  }

  @Bean
  JwtEncoder jwtEncoder(SecretKey key) {
    return new NimbusJwtEncoder(new ImmutableSecret<>(key));
  }

  @Bean
  JwtDecoder jwtDecoder(SecretKey key) {
    var decoder = NimbusJwtDecoder.withSecretKey(key).build();
    decoder.setJwtValidator(JwtValidators.createDefaultWithIssuer("jiangu"));
    return decoder;
  }

  @Bean
  SecurityFilterChain security(HttpSecurity http, AccountMapper accounts, ObjectMapper json)
      throws Exception {
    org.springframework.security.web.AuthenticationEntryPoint unauth =
        (req, res, e) -> {
          res.setStatus(401);
          res.setContentType("application/json;charset=UTF-8");
          json.writeValue(res.getWriter(), Reply.error("登录已失效，请重新登录"));
        };
    return http.csrf(c -> c.disable())
        .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        .authorizeHttpRequests(
            r ->
                r.requestMatchers(
                        HttpMethod.GET,
                        "/",
                        "/index.html",
                        "/assets/**",
                        "/images/**",
                        "/seal.svg",
                        "/brush.woff2",
                        "/MaShanZheng-LICENSE.txt",
                        "/collection",
                        "/lost",
                        "/stats",
                        "/admin",
                        "/register",
                        "/item/*")
                    .permitAll()
                    .requestMatchers(HttpMethod.POST, "/api/login", "/api/register")
                    .permitAll()
                    .requestMatchers(
                        HttpMethod.GET,
                        "/api/relics",
                        "/api/relics/*",
                        "/api/categories",
                        "/api/stats")
                    .permitAll()
                    .requestMatchers("/api/users/**", "/api/categories/**", "/api/relics/**")
                    .hasRole("ADMIN")
                    .requestMatchers("/api/me")
                    .authenticated()
                    .anyRequest()
                    .denyAll())
        .oauth2ResourceServer(
            o ->
                o.authenticationEntryPoint(unauth)
                    .jwt(
                        j ->
                            j.jwtAuthenticationConverter(
                                jwt -> {
                                  Account a = accounts.selectById(Long.parseLong(jwt.getSubject()));
                                  if (a == null
                                      || !a.getEnabled()
                                      || !a.getRevision()
                                          .equals(((Number) jwt.getClaim("rev")).intValue()))
                                    throw new BadCredentialsException("账户已变更");
                                  return new JwtAuthenticationToken(
                                      jwt,
                                      List.of(
                                          new SimpleGrantedAuthority("ROLE_" + a.getAuthority())));
                                })))
        .exceptionHandling(
            h ->
                h.authenticationEntryPoint(unauth)
                    .accessDeniedHandler(
                        (req, res, e) -> {
                          res.setStatus(403);
                          res.setContentType("application/json;charset=UTF-8");
                          json.writeValue(res.getWriter(), Reply.error("当前账户无操作权限"));
                        }))
        .build();
  }
}

@RestController
@RequestMapping("/api")
@lombok.RequiredArgsConstructor
class AuthController {
  private final AccountMapper accounts;
  private final PasswordEncoder passwords;
  private final JwtEncoder encoder;
  private final MuseumService service;

  record Registration(
      @NotNull @Pattern(regexp = "[a-zA-Z0-9_.-]{3,40}") String username,
      @NotBlank @Size(min = 10, max = 72) String password,
      @Size(max = 40) String nickname) {}

  @PostMapping("/register")
  Reply register(@Valid @RequestBody Registration form) {
    // The public DTO deliberately excludes account IDs, roles and activation flags.
    String nickname =
        form.nickname() == null || form.nickname().isBlank()
            ? form.username()
            : form.nickname().trim();
    try {
      service.account(
          null,
          new AccountForm(form.username(), form.password(), nickname, "VISITOR", true, null),
          0L);
    } catch (org.springframework.dao.DuplicateKeyException duplicate) {
      throw new Problem(409, "该用户名已被使用，请换一个用户名");
    }
    return login(new Login(form.username(), form.password()));
  }

  record Login(
      @NotBlank @Size(max = 40) String username, @NotBlank @Size(max = 72) String password) {}

  @PostMapping("/login")
  Reply login(@Valid @RequestBody Login login) {
    Account user =
        accounts.selectOne(
            Wrappers.<Account>lambdaQuery().eq(Account::getUsername, login.username()));
    if (user == null
        || !user.getEnabled()
        || !passwords.matches(login.password(), user.getPasswordHash()))
      throw new Problem(401, "用户名或密码错误，或账户已停用");
    Instant now = Instant.now();
    var claims =
        JwtClaimsSet.builder()
            .issuer("jiangu")
            .subject(user.getId().toString())
            .issuedAt(now)
            .expiresAt(now.plusSeconds(7200))
            .claim("rev", user.getRevision())
            .build();
    var token =
        encoder.encode(
            JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims));
    return Reply.ok(Map.of("token", token.getTokenValue(), "user", user));
  }

  @GetMapping("/me")
  Reply me(JwtAuthenticationToken principal) {
    return Reply.ok(accounts.selectById(Long.valueOf(principal.getName())));
  }
}
