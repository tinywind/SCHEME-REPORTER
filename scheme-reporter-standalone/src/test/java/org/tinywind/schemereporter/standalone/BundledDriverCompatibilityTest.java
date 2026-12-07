package org.tinywind.schemereporter.standalone;

import com.mysql.cj.x.protobuf.MysqlxDatatypes;
import org.junit.Test;

import java.sql.Driver;

import static org.junit.Assert.*;

public class BundledDriverCompatibilityTest {
    @Test
    public void sixBundledDriversLoadAndRecognizeTheirJdbcUrls() throws Exception {
        String[][] drivers = {
                {"org.h2.Driver", "jdbc:h2:mem:driver_check"},
                {"org.hsqldb.jdbc.JDBCDriver", "jdbc:hsqldb:mem:driver_check"},
                {"org.firebirdsql.jdbc.FBDriver", "jdbc:firebirdsql://127.0.0.1:1/unused"},
                {"com.mysql.cj.jdbc.Driver", "jdbc:mysql://127.0.0.1:1/unused"},
                {"org.postgresql.Driver", "jdbc:postgresql://127.0.0.1:1/unused"},
                {"org.sqlite.JDBC", "jdbc:sqlite::memory:"}
        };
        for (String[] entry : drivers) {
            Driver driver = (Driver) Class.forName(entry[0]).getConstructor().newInstance();
            assertTrue(entry[0], driver.acceptsURL(entry[1]));
        }
    }

    @Test
    public void mysqlGeneratedProtobufMessagesRoundTripWithBundledRuntime() throws Exception {
        MysqlxDatatypes.Any message = MysqlxDatatypes.Any.newBuilder()
                .setType(MysqlxDatatypes.Any.Type.SCALAR)
                .setScalar(MysqlxDatatypes.Scalar.newBuilder()
                        .setType(MysqlxDatatypes.Scalar.Type.V_UINT).setVUnsignedInt(42L))
                .build();
        MysqlxDatatypes.Any parsed = MysqlxDatatypes.Any.parseFrom(message.toByteArray());
        assertEquals(message, parsed);
        assertEquals(42L, parsed.getScalar().getVUnsignedInt());
    }
}
