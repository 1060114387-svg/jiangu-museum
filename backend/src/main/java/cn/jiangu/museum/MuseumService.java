package cn.jiangu.museum;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import jakarta.validation.*;
import jakarta.validation.constraints.*;
import java.util.*;
import org.springframework.cache.annotation.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

record Search(
    String q,
    Long categoryId,
    String dynasty,
    String status,
    boolean lost,
    boolean selected,
    String sort,
    int page,
    int size) {}

record AccountForm(
    @NotNull @Pattern(regexp = "[a-zA-Z0-9_.-]{3,40}") String username,
    @Size(max = 72) String password,
    @NotBlank @Size(max = 40) String nickname,
    @NotNull @Pattern(regexp = "ADMIN|VISITOR") String authority,
    @NotNull Boolean enabled,
    Integer revision) {}

@Service
@lombok.RequiredArgsConstructor
class MuseumService {
  private final RelicMapper relics;
  private final CategoryMapper categories;
  private final AccountMapper accounts;
  private final PasswordEncoder passwords;

  Page<Relic> search(Search s) {
    var query = Wrappers.<Relic>lambdaQuery();
    String term = s.q().trim();
    if (!term.isEmpty()) {
      String like = term.replace("!", "!!").replace("%", "!%").replace("_", "!_");
      query.and(
          w ->
              w.apply("name LIKE {0} ESCAPE '!'", "%" + like + "%")
                  .or()
                  .apply("code LIKE {0} ESCAPE '!'", like + "%"));
    }
    query
        .eq(s.categoryId() != null, Relic::getCategoryId, s.categoryId())
        .eq(!s.dynasty().isEmpty(), Relic::getDynasty, s.dynasty())
        .eq(!s.status().isEmpty(), Relic::getStatus, s.status())
        .ne(!s.lost(), Relic::getStatus, "流失")
        .gt(s.selected(), Relic::getFeatured, 0);
    switch (s.sort()) {
      case "name" -> query.orderByAsc(Relic::getName);
      case "code" -> query.orderByAsc(Relic::getCode);
      case "latest" -> query.orderByDesc(Relic::getId);
      default -> query.orderByDesc(Relic::getFeatured);
    }
    query.orderByAsc(Relic::getId);
    return relics.selectPage(
        new Page<>(Math.max(1, s.page()), Math.max(1, Math.min(s.size(), 100))), query);
  }

  Relic detail(long id) {
    return require(relics.selectById(id));
  }

  @Cacheable("statistics")
  public Overview overview() {
    return new Overview(relics.byCategory(), relics.byDynasty(), relics.byStatus());
  }

  @Cacheable("categories")
  public List<Category> categories() {
    return categories.selectList(Wrappers.<Category>lambdaQuery().orderByAsc(Category::getId));
  }

  @Transactional
  @CacheEvict(value = "statistics", allEntries = true)
  public void save(Long id, Relic item) {
    if (categories.lock(item.getCategoryId()) == null) throw new Problem(400, "请选择有效的类别");
    String img = item.getImage();
    if (!img.matches("/images/[0-9]+\\.webp")
        && !img.matches("data:image/(webp|jpeg|png);base64,[A-Za-z0-9+/]+=*"))
      throw new Problem(400, "请使用 JPG、PNG 或 WebP 图片");
    item.setId(id);
    item.setCode(item.getCode().trim());
    item.setName(item.getName().trim());
    if (id == null) {
      item.setRevision(0);
      relics.insert(item);
    } else {
      checkVersion(item.getRevision());
      checkUpdated(relics.updateById(item));
    }
  }

  @Transactional
  @CacheEvict(value = "statistics", allEntries = true)
  public void delete(long id) {
    require(relics.deleteById(id) == 1 ? id : null);
  }

  @Transactional
  @CacheEvict(
      value = {"categories", "statistics"},
      allEntries = true)
  public void category(Long id, Category category) {
    category.setId(id);
    category.setName(category.getName().trim());
    if (id == null) categories.insert(category);
    else checkUpdated(categories.updateById(category));
  }

  @Transactional
  @CacheEvict(
      value = {"categories", "statistics"},
      allEntries = true)
  public void deleteCategory(long id) {
    require(categories.lock(id));
    if (categories.referencesCount(id) > 0) throw new Problem(409, "类别下仍有档案或历史记录，无法删除");
    categories.deleteById(id);
  }

  List<Account> users() {
    return accounts.selectList(Wrappers.<Account>lambdaQuery().orderByAsc(Account::getId));
  }

  @Transactional
  public void account(Long id, AccountForm form, long actor) {
    var account = id == null ? new Account() : require(accounts.selectById(id));
    if (id != null && id == actor && (!form.enabled() || !form.authority().equals("ADMIN")))
      throw new Problem(409, "不能停用自己或移除自己的管理员权限");
    if (id == null || (form.password() != null && !form.password().isEmpty())) {
      if (form.password() == null
          || form.password().trim().length() < 10
          || form.password().getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72)
        throw new Problem(400, "密码至少 10 个字符且不超过 72 字节");
      account.setPasswordHash(passwords.encode(form.password()));
    }
    account.setUsername(form.username());
    account.setNickname(form.nickname());
    account.setEnabled(form.enabled());
    account.setAuthority(form.authority());
    if (id == null) accounts.insert(account);
    else {
      checkVersion(form.revision());
      account.setRevision(form.revision());
      checkUpdated(accounts.updateById(account));
    }
  }

  private static void checkVersion(Integer version) {
    if (version == null) throw new Problem(400, "缺少版本号");
  }

  private static void checkUpdated(int count) {
    if (count != 1) throw new Problem(409, "档案已变更，请刷新后再试");
  }

  private static <T> T require(T value) {
    if (value == null) throw new Problem(404, "记录不存在或已删除");
    return value;
  }
}
