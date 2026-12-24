package cn.jiangu.museum;

import jakarta.validation.Valid;
import java.security.Principal;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

record Reply(boolean success, Object data, String message) {
  static Reply ok(Object data) {
    return new Reply(true, data, "操作成功");
  }

  static Reply error(String message) {
    return new Reply(false, null, message);
  }
}

class Problem extends RuntimeException {
  final int status;

  Problem(int status, String message) {
    super(message);
    this.status = status;
  }
}

@RestControllerAdvice
class Advice {
  @ExceptionHandler(Problem.class)
  ResponseEntity<Reply> business(Problem e) {
    return ResponseEntity.status(e.status).body(Reply.error(e.getMessage()));
  }

  @ExceptionHandler({
    MethodArgumentNotValidException.class,
    MethodArgumentTypeMismatchException.class,
    HttpMessageNotReadableException.class
  })
  ResponseEntity<Reply> input() {
    return ResponseEntity.badRequest().body(Reply.error("请检查必填项、字段长度或格式"));
  }

  @ExceptionHandler(DataIntegrityViolationException.class)
  ResponseEntity<Reply> conflict() {
    return ResponseEntity.status(409).body(Reply.error("编号、类别或用户名已存在，或记录仍有关联"));
  }
}

@RestController
@RequestMapping("/api")
@lombok.RequiredArgsConstructor
class Api {
  private final MuseumService service;

  @GetMapping("/relics")
  Reply list(
      @RequestParam(defaultValue = "") String q,
      @RequestParam(required = false) Long categoryId,
      @RequestParam(defaultValue = "") String dynasty,
      @RequestParam(defaultValue = "") String status,
      @RequestParam(defaultValue = "false") boolean lost,
      @RequestParam(defaultValue = "false") boolean selected,
      @RequestParam(defaultValue = "featured") String sort,
      @RequestParam(defaultValue = "1") int page,
      @RequestParam(defaultValue = "12") int size) {
    return Reply.ok(
        service.search(
            new Search(q, categoryId, dynasty, status, lost, selected, sort, page, size)));
  }

  @GetMapping("/relics/{id}")
  Reply get(@PathVariable long id) {
    return Reply.ok(service.detail(id));
  }

  @PostMapping("/relics")
  Reply create(@RequestBody @Valid Relic item) {
    service.save(null, item);
    return Reply.ok(item);
  }

  @PutMapping("/relics/{id}")
  Reply update(@PathVariable long id, @RequestBody @Valid Relic item) {
    service.save(id, item);
    return Reply.ok(item);
  }

  @DeleteMapping("/relics/{id}")
  Reply delete(@PathVariable long id) {
    service.delete(id);
    return Reply.ok(null);
  }

  @GetMapping("/categories")
  Reply categories() {
    return Reply.ok(service.categories());
  }

  @PostMapping("/categories")
  Reply createCategory(@RequestBody @Valid Category category) {
    service.category(null, category);
    return Reply.ok(category);
  }

  @PutMapping("/categories/{id}")
  Reply editCategory(@PathVariable long id, @RequestBody @Valid Category category) {
    service.category(id, category);
    return Reply.ok(category);
  }

  @DeleteMapping("/categories/{id}")
  Reply deleteCategory(@PathVariable long id) {
    service.deleteCategory(id);
    return Reply.ok(null);
  }

  @GetMapping("/stats")
  Reply stats() {
    return Reply.ok(service.overview());
  }

  @GetMapping("/users")
  Reply users() {
    return Reply.ok(service.users());
  }

  @PostMapping("/users")
  Reply addUser(@RequestBody @Valid AccountForm form, Principal p) {
    service.account(null, form, Long.parseLong(p.getName()));
    return Reply.ok(null);
  }

  @PutMapping("/users/{id}")
  Reply updateUser(@PathVariable long id, @RequestBody @Valid AccountForm form, Principal p) {
    service.account(id, form, Long.parseLong(p.getName()));
    return Reply.ok(null);
  }
}
