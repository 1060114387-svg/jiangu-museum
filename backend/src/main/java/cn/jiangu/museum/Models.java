package cn.jiangu.museum;

import com.baomidou.mybatisplus.annotation.*;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.*;
import java.util.List;
import lombok.Data;
import org.apache.ibatis.annotations.*;

@Data
@TableName("relic")
class Relic {
  @TableId private Long id;

  @NotBlank
  @Size(max = 40)
  private String code;

  @NotBlank
  @Size(max = 80)
  private String name;

  @NotNull private Long categoryId;

  @NotBlank
  @Size(max = 32)
  private String dynasty;

  @NotBlank
  @Size(max = 80)
  private String material;

  @Size(max = 80)
  private String dimensions = "";

  @NotBlank
  @Size(max = 100)
  private String location;

  @NotNull
  @Pattern(regexp = "在展|在库|修复中|流失")
  private String status;

  @Size(max = 3000)
  private String description = "";

  @NotBlank
  @Size(max = 1900000)
  private String image;

  @Min(0)
  @Max(99)
  @NotNull
  private Integer featured = 0;

  @JsonIgnore @TableLogic private Integer deleted;
  @Version private Integer revision;
}

@Data
@TableName("category")
class Category implements java.io.Serializable {
  @TableId private Long id;

  @NotBlank
  @Size(max = 32)
  private String name;
}

@Data
@TableName("account")
class Account {
  @TableId private Long id;
  private String username;
  @JsonIgnore private String passwordHash;
  private String nickname;
  private String authority;
  private Boolean enabled;
  @Version private Integer revision;
}

record Bucket(String label, long amount) implements java.io.Serializable {}

record Overview(List<Bucket> categories, List<Bucket> dynasties, List<Bucket> statuses)
    implements java.io.Serializable {}

@Mapper
interface RelicMapper extends BaseMapper<Relic> {
  @Select(
      "SELECT c.name AS label, count(*) AS amount FROM relic r JOIN category c ON"
          + " c.id=r.category_id WHERE r.deleted=0 GROUP BY c.name ORDER BY amount DESC,c.name")
  List<Bucket> byCategory();

  @Select(
      "SELECT dynasty AS label, count(*) AS amount FROM relic WHERE deleted=0 GROUP BY dynasty"
          + " ORDER BY amount DESC,dynasty")
  List<Bucket> byDynasty();

  @Select(
      "SELECT status AS label, count(*) AS amount FROM relic WHERE deleted=0 GROUP BY status ORDER"
          + " BY amount DESC,status")
  List<Bucket> byStatus();
}

@Mapper
interface CategoryMapper extends BaseMapper<Category> {
  @Select("SELECT id FROM category WHERE id=#{id} FOR UPDATE")
  Long lock(long id);

  @Select("SELECT COUNT(*) FROM relic WHERE category_id=#{id}")
  long referencesCount(long id);
}

@Mapper
interface AccountMapper extends BaseMapper<Account> {}
