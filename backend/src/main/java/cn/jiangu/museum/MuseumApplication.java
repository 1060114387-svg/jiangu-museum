package cn.jiangu.museum;

import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.*;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Duration;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.*;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.*;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.cache.*;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@SpringBootApplication
@EnableCaching
public class MuseumApplication {
  public static void main(String[] args) {
    SpringApplication.run(MuseumApplication.class, args);
  }

  @Bean
  MybatisPlusInterceptor plugins() {
    var plugins = new MybatisPlusInterceptor();
    plugins.addInnerInterceptor(new OptimisticLockerInnerInterceptor());
    var page = new PaginationInnerInterceptor();
    page.setMaxLimit(100L);
    plugins.addInnerInterceptor(page);
    return plugins;
  }

  @Bean
  @Profile("prod")
  RedisCacheManager redisCacheManager(RedisConnectionFactory factory) {
    var config =
        RedisCacheConfiguration.defaultCacheConfig()
            .prefixCacheNameWith("jiangu:v1:")
            .entryTtl(Duration.ofMinutes(15))
            .disableCachingNullValues();
    return RedisCacheManager.builder(factory).cacheDefaults(config).transactionAware().build();
  }
}

@Component
@lombok.RequiredArgsConstructor
class InitialData implements ApplicationRunner {
  private final AccountMapper users;
  private final CategoryMapper categories;
  private final RelicMapper relics;
  private final PasswordEncoder encoder;
  private final ObjectMapper json;

  @Value("${museum.password}")
  String password;

  @Value("${museum.seed}")
  boolean seed;

  @Override
  @Transactional
  public void run(ApplicationArguments args) throws Exception {
    if (users.selectCount(null) > 0) return;
    if (password.length() < 10
        || password.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72)
      throw new IllegalStateException("请设置 10 至 72 字节的 ADMIN_PASSWORD");
    var admin = new Account();
    admin.setUsername("guan");
    admin.setNickname("馆务管理员");
    admin.setEnabled(true);
    admin.setAuthority("ADMIN");
    admin.setPasswordHash(encoder.encode(password));
    users.insert(admin);
    var ids = new ArrayList<Long>();
    for (String name : List.of("青铜器", "陶瓷器", "玉石器", "金银器", "雕塑", "书画")) {
      var category = new Category();
      category.setName(name);
      categories.insert(category);
      ids.add(category.getId());
    }
    if (seed)
      try (var in = new ClassPathResource("collection.json").getInputStream()) {
        List<Relic> items = json.readValue(in, new TypeReference<>() {});
        for (var item : items) {
          item.setCategoryId(ids.get(item.getCategoryId().intValue() - 1));
          relics.insert(item);
        }
      }
  }
}

// The optional bundled build serves Vue history routes from the same origin.
@org.springframework.stereotype.Controller
class GalleryRoutes {
  @org.springframework.web.bind.annotation.GetMapping({
    "/collection",
    "/lost",
    "/stats",
    "/admin",
    "/register",
    "/item/{id}"
  })
  String index() {
    return "forward:/index.html";
  }
}
