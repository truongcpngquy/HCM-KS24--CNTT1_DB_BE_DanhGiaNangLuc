package vn.rikkei.cinemabox;

import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataAccessException;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class Phase1ApiAndSqlTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private String loadSql(String relativePath) throws Exception {
        String raw = Files.readString(Path.of(relativePath), StandardCharsets.UTF_8);
        return Arrays.stream(raw.split("\\R"))
                .filter(line -> !line.trim().startsWith("--"))
                .collect(Collectors.joining("\n"))
                .trim()
                .replaceAll(";\\s*$", "");
    }

    @Test
    void sqlInternQueriesMatchExpectedColumnsAndOrder() throws Exception {
        List<Map<String, Object>> i1 = jdbcTemplate.queryForList(loadSql("sql/intern/i1_phim_dai.sql"));
        assertEquals(3, i1.size());
        assertEquals(List.of("title", "genre", "duration_min"),
                List.copyOf(i1.get(0).keySet()).stream().map(String::toLowerCase).toList());
        assertEquals("Lời Hứa Năm Ấy", i1.get(0).get("title"));
        assertEquals("Ba Chàng Ngốc Ở Đà Lạt", i1.get(1).get("title"));
        assertEquals("Nụ Cười Mùa Thu", i1.get(2).get("title"));

        List<Map<String, Object>> i2 = jdbcTemplate.queryForList(loadSql("sql/intern/i2_suat_theo_gia.sql"));
        assertEquals(3, i2.size());
        assertEquals(List.of("title", "room_name", "start_time", "price"),
                List.copyOf(i2.get(0).keySet()).stream().map(String::toLowerCase).toList());
        assertEquals(110000L, ((Number) i2.get(0).get("price")).longValue());
        assertEquals(100000L, ((Number) i2.get(1).get("price")).longValue());
        assertEquals(90000L, ((Number) i2.get(2).get("price")).longValue());

        List<Map<String, Object>> i3 = jdbcTemplate.queryForList(loadSql("sql/intern/i3_ve_da_huy.sql"));
        assertEquals(2, i3.size());
        assertEquals(List.of("booking_id", "full_name", "email", "title", "created_at"),
                List.copyOf(i3.get(0).keySet()).stream().map(String::toLowerCase).toList());
        assertEquals(8L, ((Number) i3.get(0).get("booking_id")).longValue());
        assertEquals(3L, ((Number) i3.get(1).get("booking_id")).longValue());
    }

    @Test
    void sqlFresherQueriesAndPromotionsConstraintsWork() throws Exception {
        List<Map<String, Object>> f2 = jdbcTemplate.queryForList(loadSql("sql/fresher/f2_doanh_thu_theo_phong.sql"));
        assertEquals(4, f2.size());
        assertEquals(List.of("room_name", "so_suat", "doanh_thu"),
                List.copyOf(f2.get(0).keySet()).stream().map(String::toLowerCase).toList());
        assertEquals("Phòng IMAX", f2.get(0).get("room_name"));
        assertEquals(4L, ((Number) f2.get(0).get("so_suat")).longValue());
        assertEquals(1254000L, ((Number) f2.get(0).get("doanh_thu")).longValue());

        List<Map<String, Object>> f3 = jdbcTemplate.queryForList(loadSql("sql/fresher/f3_phim_ban_chay.sql"));
        assertEquals(3, f3.size());
        assertEquals(List.of("title", "so_luot_dat", "tong_ve"),
                List.copyOf(f3.get(0).keySet()).stream().map(String::toLowerCase).toList());
        assertEquals("Biệt Đội Sấm Sét", f3.get(0).get("title"));
        assertEquals(3L, ((Number) f3.get(0).get("so_luot_dat")).longValue());
        assertEquals(9L, ((Number) f3.get(0).get("tong_ve")).longValue());
        assertEquals("Hành Tinh Cát Đỏ", f3.get(1).get("title"));
        assertEquals(2L, ((Number) f3.get(1).get("so_luot_dat")).longValue());
        assertEquals(8L, ((Number) f3.get(1).get("tong_ve")).longValue());
        assertEquals("Nụ Cười Mùa Thu", f3.get(2).get("title"));
        assertEquals(2L, ((Number) f3.get(2).get("so_luot_dat")).longValue());
        assertEquals(3L, ((Number) f3.get(2).get("tong_ve")).longValue());

        jdbcTemplate.execute("DROP TABLE IF EXISTS promotions");
        jdbcTemplate.execute(loadSql("sql/fresher/f1_promotions.sql"));
        try {
            jdbcTemplate.update(
                    "INSERT INTO promotions (code, discount_percent, movie_id, valid_from, valid_to) VALUES (?, ?, ?, ?, ?)",
                    "SALE10", 10, null, "2026-12-01", "2026-12-01");
            jdbcTemplate.update(
                    "INSERT INTO promotions (code, discount_percent, movie_id, valid_from, valid_to) VALUES (?, ?, ?, ?, ?)",
                    "MAX50", 50, 1L, "2026-12-01", "2026-12-31");

            Map<String, Object> row = jdbcTemplate.queryForMap("SELECT * FROM promotions WHERE code = 'SALE10'");
            assertNotNull(row.get("id"));
            assertNotNull(row.get("created_at"));

            // Duplicate code
            assertThrows(DataAccessException.class, () -> jdbcTemplate.update(
                    "INSERT INTO promotions (code, discount_percent, movie_id, valid_from, valid_to) VALUES (?, ?, ?, ?, ?)",
                    "SALE10", 15, null, "2026-12-01", "2026-12-02"));
            // Invalid discount_percent
            assertThrows(DataAccessException.class, () -> jdbcTemplate.update(
                    "INSERT INTO promotions (code, discount_percent, movie_id, valid_from, valid_to) VALUES (?, ?, ?, ?, ?)",
                    "BAD0", 0, null, "2026-12-01", "2026-12-02"));
            assertThrows(DataAccessException.class, () -> jdbcTemplate.update(
                    "INSERT INTO promotions (code, discount_percent, movie_id, valid_from, valid_to) VALUES (?, ?, ?, ?, ?)",
                    "BAD51", 51, null, "2026-12-01", "2026-12-02"));
            // Invalid movie_id FK
            assertThrows(DataAccessException.class, () -> jdbcTemplate.update(
                    "INSERT INTO promotions (code, discount_percent, movie_id, valid_from, valid_to) VALUES (?, ?, ?, ?, ?)",
                    "BADFK", 10, 9999L, "2026-12-01", "2026-12-02"));
            // valid_to < valid_from
            assertThrows(DataAccessException.class, () -> jdbcTemplate.update(
                    "INSERT INTO promotions (code, discount_percent, movie_id, valid_from, valid_to) VALUES (?, ?, ?, ?, ?)",
                    "BADDATE", 10, null, "2026-12-10", "2026-12-01"));
            // code > 20 chars
            assertThrows(DataAccessException.class, () -> jdbcTemplate.update(
                    "INSERT INTO promotions (code, discount_percent, movie_id, valid_from, valid_to) VALUES (?, ?, ?, ?, ?)",
                    "123456789012345678901", 10, null, "2026-12-01", "2026-12-02"));
            // NULL required column
            assertThrows(DataAccessException.class, () -> jdbcTemplate.update(
                    "INSERT INTO promotions (code, discount_percent, movie_id, valid_from, valid_to) VALUES (?, ?, ?, ?, ?)",
                    null, 10, null, "2026-12-01", "2026-12-02"));
        } finally {
            jdbcTemplate.execute("DROP TABLE IF EXISTS promotions");
        }
    }

    @Test
    void bookingDetailEndpointWorksAndHandlesNotFound() throws Exception {
        mvc.perform(get("/api/bookings/3"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(3))
                .andExpect(jsonPath("$.customerName").value("Nguyễn Văn An"))
                .andExpect(jsonPath("$.movieTitle").value("Hành Tinh Cát Đỏ"))
                .andExpect(jsonPath("$.startTime").value("2026-12-04T20:30:00"))
                .andExpect(jsonPath("$.quantity").value(2))
                .andExpect(jsonPath("$.totalAmount").value(180000))
                .andExpect(jsonPath("$.status").value("CANCELLED"));

        mvc.perform(get("/api/bookings/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CONFIRMED"));

        mvc.perform(get("/api/bookings/9999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("NOT_FOUND"))
                .andExpect(jsonPath("$.path").value("/api/bookings/9999"));

        mvc.perform(get("/api/bookings/abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("BAD_REQUEST"));
    }

    @Test
    void customerEndpointsCreateGetListAndValidate() throws Exception {
        String createBody = """
                {
                  "fullName": "Trần Thị Thu",
                  "email": "thu.tran@example.com",
                  "phone": "0912345678"
                }
                """;
        mvc.perform(post("/api/customers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.fullName").value("Trần Thị Thu"))
                .andExpect(jsonPath("$.email").value("thu.tran@example.com"))
                .andExpect(jsonPath("$.phone").value("0912345678"))
                .andExpect(jsonPath("$.memberLevel").value("STANDARD"))
                .andExpect(jsonPath("$.createdAt").exists());

        // Duplicate email -> 409 CONFLICT
        mvc.perform(post("/api/customers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createBody))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("CONFLICT"));

        // Invalid fields -> 400 VALIDATION_FAILED with details
        String invalidBody = """
                {
                  "fullName": "   ",
                  "email": "khong-phai-email",
                  "phone": "12345",
                  "memberLevel": "VIP"
                }
                """;
        mvc.perform(post("/api/customers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidBody))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.details[*].field", hasItem("fullName")))
                .andExpect(jsonPath("$.details[*].field", hasItem("email")))
                .andExpect(jsonPath("$.details[*].field", hasItem("phone")))
                .andExpect(jsonPath("$.details[*].field", hasItem("memberLevel")));

        // Malformed JSON -> 400 BAD_REQUEST
        mvc.perform(post("/api/customers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{broken-json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("BAD_REQUEST"));

        // Get by id & not found
        mvc.perform(get("/api/customers/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.fullName").value("Nguyễn Văn An"));

        mvc.perform(get("/api/customers/9999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("NOT_FOUND"));

        // Pagination default + ordering (newest createdAt first)
        mvc.perform(get("/api/customers"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(5))
                .andExpect(jsonPath("$.totalElements", greaterThanOrEqualTo(9)))
                .andExpect(jsonPath("$.content", hasSize(5)))
                .andExpect(jsonPath("$.content[0].email").value("thu.tran@example.com"));

        // Out-of-range page -> 200 empty content
        mvc.perform(get("/api/customers?page=99&size=5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(0)))
                .andExpect(jsonPath("$.totalElements", greaterThanOrEqualTo(9)));

        // Bad page / size -> 400 BAD_REQUEST
        mvc.perform(get("/api/customers?page=-1"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("BAD_REQUEST"));

        mvc.perform(get("/api/customers?size=21"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("BAD_REQUEST"));

        mvc.perform(get("/api/customers?size=0"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("BAD_REQUEST"));

        mvc.perform(get("/api/customers?page=abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("BAD_REQUEST"));

        assertTrue(true);
    }
}
