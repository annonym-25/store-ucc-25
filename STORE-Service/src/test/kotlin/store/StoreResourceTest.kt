package store

import io.quarkus.test.junit.QuarkusTest
import io.restassured.RestAssured.given
import org.junit.jupiter.api.Disabled
import org.junit.jupiter.api.Test
import java.io.File

@QuarkusTest
class StoreResourceTest {


    @Test
    @Disabled
    fun testStoreFile() {
        println("Testing upload…")
        given()
            .multiPart("file", File("test.txt"))
            .multiPart("name", "test.txt")
            .post("/store")
            .then()
            .statusCode(200)
    }

}