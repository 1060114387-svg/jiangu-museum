package cn.jiangu.museum;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@SpringBootTest(
    properties = {
      "spring.datasource.url=jdbc:h2:mem:qa;MODE=MySQL;DATABASE_TO_LOWER=TRUE",
      "museum.password=TestAdmin2026"
    })
@AutoConfigureMockMvc
@ActiveProfiles("demo")
class MuseumTest {
  @Autowired MockMvc mvc;
  @Autowired ObjectMapper json;

  private JsonNode call(MockHttpServletRequestBuilder req, String token, Object data, int status)
      throws Exception {
    if (token != null) req.header("Authorization", "Bearer " + token);
    if (data != null)
      req.contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsBytes(data));
    var res = mvc.perform(req).andExpect(status().is(status)).andReturn().getResponse();
    return json.readTree(res.getContentAsByteArray()).path("data");
  }

  private String login(String username, String password) throws Exception {
    return call(post("/api/login"), null, new AuthController.Login(username, password), 200)
        .path("token")
        .asText();
  }

  @Test
  void searchAndPaging() throws Exception {
    var page =
        call(
            get("/api/relics")
                .param("q", "青花")
                .param("categoryId", "2")
                .param("dynasty", "元")
                .param("status", "在展"),
            null,
            null,
            200);
    assertEquals(1, page.get("total").asInt());
    assertEquals("青花狮耳罐", page.at("/records/0/name").asText());
    assertEquals(0, call(get("/api/relics").param("q", "%"), null, null, 200).get("total").asInt());
    assertEquals(
        2, call(get("/api/relics").param("page", "3"), null, null, 200).get("records").size());
  }

  @Test
  void categoriesAndCache() throws Exception {
    String token = login("guan", "TestAdmin2026");
    var before = call(get("/api/categories"), null, null, 200);
    var category = call(post("/api/categories"), token, java.util.Map.of("name", "测试类"), 200);
    assertEquals(before.size() + 1, call(get("/api/categories"), null, null, 200).size());
    call(delete("/api/categories/1"), token, null, 409);
    call(delete("/api/categories/" + category.get("id")), token, null, 200);
    assertEquals(before.size(), call(get("/api/categories"), null, null, 200).size());
  }

  @Test
  void registrationCannotGrantPrivileges() throws Exception {
    var form =
        java.util.Map.of(
            "username",
            "visitor01",
            "nickname",
            "游客甲",
            "password",
            "Visitor2026!",
            "authority",
            "ADMIN",
            "enabled",
            false,
            "id",
            1);
    var registration = call(post("/api/register"), null, form, 200);
    assertEquals("VISITOR", registration.at("/user/authority").asText());
    assertFalse(registration.path("user").has("passwordHash"));
    String token = registration.path("token").asText();
    assertEquals("visitor01", call(get("/api/me"), token, null, 200).path("username").asText());
    call(post("/api/register"), null, form, 409);
    call(post("/api/register"), null, new AuthController.Login("bad name", "short"), 400);
    String visitor = login("visitor01", "Visitor2026!");
    var item = call(get("/api/relics/1"), visitor, null, 200);
    assertFalse(item.has("source"));
    call(get("/api/users"), visitor, null, 403);
    call(post("/api/users"), visitor, form, 403);
    call(put("/api/users/1"), visitor, form, 403);
    call(post("/api/categories"), visitor, null, 403);
    call(post("/api/relics"), visitor, item, 403);
    call(put("/api/relics/1"), visitor, item, 403);
    call(delete("/api/relics/1"), visitor, null, 403);
    String admin = login("guan", "TestAdmin2026");
    var user = (ObjectNode) registration.path("user");
    user.put("enabled", false);
    call(put("/api/users/" + user.get("id")), admin, user, 200);
    call(get("/api/me"), visitor, null, 401);
  }

  @Test
  void permissionsAndLifecycle() throws Exception {
    call(post("/api/relics"), null, null, 401);
    call(post("/api/login"), null, new AuthController.Login("guan", "wrong"), 401);
    String admin = login("guan", "TestAdmin2026");
    call(get("/api/users"), admin, null, 200);
    call(post("/api/relics"), admin, java.util.Map.of(), 400);
    var item = (ObjectNode) call(get("/api/relics/1"), null, null, 200);
    item.put("code", "TEST-0001");
    var result = (ObjectNode) call(post("/api/relics"), admin, item, 200);
    String url = "/api/relics/" + result.path("id");
    call(post("/api/relics"), admin, item, 409);
    result.put("name", "测试器物");
    call(put(url), admin, result, 200);
    call(put(url), admin, result, 409);
    call(delete(url), admin, null, 200);
    call(get(url), null, null, 404);
  }
}
