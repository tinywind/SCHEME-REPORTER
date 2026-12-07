package org.tinywind.schemereporter;

import com.itextpdf.kernel.pdf.PdfDocument;
import com.itextpdf.kernel.pdf.PdfReader;
import com.itextpdf.kernel.pdf.canvas.parser.PdfTextExtractor;
import guru.nidi.graphviz.engine.Graphviz;
import guru.nidi.graphviz.engine.GraphvizJdkEngine;
import org.apache.poi.ss.usermodel.*;
import org.junit.*;
import org.junit.rules.TemporaryFolder;
import org.tinywind.schemereporter.jaxb.Configuration;
import org.tinywind.schemereporter.jaxb.Database;
import org.tinywind.schemereporter.jaxb.Generator;
import org.tinywind.schemereporter.jaxb.Jdbc;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import java.util.UUID;
import java.util.zip.ZipFile;

import static org.junit.Assert.*;

public class ReportExportContractIT {
    private static String sharedJdbcUrl;

    @Rule
    public TemporaryFolder temporary = new TemporaryFolder(new File("target"));

    @BeforeClass
    public static void prepareSharedEnvironment() throws Exception {
        Graphviz.useEngine(new GraphvizJdkEngine());
        sharedJdbcUrl = createRelatedTablesDatabase();
    }

    @AfterClass
    public static void shutdownSharedEnvironment() throws Exception {
        shutdownMemoryDatabase(sharedJdbcUrl);
        sharedJdbcUrl = null;
    }

    private static String createRelatedTablesDatabase() throws Exception {
        String url = "jdbc:h2:mem:report_" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1";
        try (Connection connection = DriverManager.getConnection(url, "sa", "");
             Statement statement = connection.createStatement()) {
            statement.execute("CREATE TABLE authors (id BIGINT CONSTRAINT pk_authors PRIMARY KEY, name VARCHAR(80) NOT NULL)");
            statement.execute("CREATE TABLE books (id BIGINT PRIMARY KEY, author_id BIGINT NOT NULL, title VARCHAR(120), CONSTRAINT book_author FOREIGN KEY(author_id) REFERENCES authors(id))");
            statement.execute("COMMENT ON COLUMN books.title IS 'Title & note'");
            statement.execute("COMMENT ON TABLE books IS 'Books & editions'");
        }
        return url;
    }

    private static void shutdownMemoryDatabase(String url) throws Exception {
        if (url != null) {
            try (Connection connection = DriverManager.getConnection(url, "sa", "");
                 Statement statement = connection.createStatement()) {
                statement.execute("SHUTDOWN");
            }
        }
    }

    @Test
    public void htmlContainsRealSchemaAndRelationshipSvg() throws Exception {
        Path output = generate("html", null);
        String html = Files.readString(output, StandardCharsets.UTF_8);
        assertTrue(html, html.contains("AUTHORS"));
        assertTrue(html, html.contains("BOOKS"));
        assertTrue(html, html.contains("AUTHOR_ID"));
        assertTrue(html, html.contains("<svg"));
        assertTrue(html, html.contains("Title &amp; note"));
        assertTrue(html, html.contains("<i>Books &amp; editions</i>"));
    }

    @Test
    public void enumColumnLinksToItsHeading() throws Exception {
        String isolatedUrl = createRelatedTablesDatabase();
        try {
            try (Connection connection = DriverManager.getConnection(isolatedUrl, "sa", "");
                 Statement statement = connection.createStatement()) {
                statement.execute("CREATE DOMAIN book_state AS ENUM ('pending', 'sent')");
                statement.execute("ALTER TABLE books ADD state book_state");
            }
            Path directory = temporary.newFolder("enum").toPath();
            Configuration config = configuration(isolatedUrl, "html", directory, null);
            config.getDatabase().setIncludes("AUTHORS|BOOKS|BOOK_STATE");
            SchemeReporter.generate(config);

            String html = Files.readString(directory.resolve("PUBLIC.html"));
            assertTrue(html, html.contains("id=\"enum$BOOK_STATE\""));
            assertTrue(html, html.contains("href=\"#enum$BOOK_STATE\""));
        } finally {
            shutdownMemoryDatabase(isolatedUrl);
        }
    }

    @Test
    public void overviewIncludesOneEdgePerPairOfReportedTables() throws Exception {
        String isolatedUrl = createRelatedTablesDatabase();
        try {
            try (Connection connection = DriverManager.getConnection(isolatedUrl, "sa", "");
                 Statement statement = connection.createStatement()) {
                statement.execute("CREATE SCHEMA archive");
                statement.execute("CREATE TABLE archive.authors (id BIGINT PRIMARY KEY)");
                statement.execute("CREATE TABLE archive.warehouses (id BIGINT PRIMARY KEY)");
                statement.execute("ALTER TABLE authors ADD archived_id BIGINT REFERENCES archive.authors(id)");
                statement.execute("ALTER TABLE books ADD warehouse_id BIGINT REFERENCES archive.warehouses(id)");
                statement.execute("ALTER TABLE books ADD editor_id BIGINT REFERENCES authors(id)");
            }
            Path directory = temporary.newFolder("overview").toPath();
            Configuration config = configuration(isolatedUrl, "html", directory, null);
            config.getDatabase().setIncludes("AUTHORS|BOOKS|WAREHOUSES");
            SchemeReporter.generate(config);

            String html = Files.readString(directory.resolve("PUBLIC.html"));
            String overview = html.substring(html.indexOf("<svg"), html.indexOf("</svg>"));
            assertEquals(2, overview.split("class=\"node\"", -1).length - 1);
            assertEquals(1, overview.split("class=\"edge\"", -1).length - 1);
            assertFalse(overview, overview.contains("WAREHOUSES"));
        } finally {
            shutdownMemoryDatabase(isolatedUrl);
        }
    }

    @Test
    public void pdfContainsReadableTableAndColumnText() throws Exception {
        try (PdfDocument pdf = new PdfDocument(new PdfReader(generate("pdf", null).toString()))) {
            assertTrue(pdf.getNumberOfPages() > 0);
            StringBuilder text = new StringBuilder();
            for (int page = 1; page <= pdf.getNumberOfPages(); page++) {
                text.append(PdfTextExtractor.getTextFromPage(pdf.getPage(page)));
            }
            assertTrue(text.toString(), text.toString().contains("AUTHORS"));
            assertTrue(text.toString(), text.toString().contains("BOOKS"));
            assertTrue(text.toString(), text.toString().contains("AUTHOR_ID"));
        }
    }

    @Test
    public void excelContainsForeignKeyAndColumnDescription() throws Exception {
        Path output = generate("excel", null);
        File[] descriptors = new File("/proc/self/fd").listFiles();
        if (descriptors != null) {
            for (File descriptor : descriptors)
                assertNotEquals("Workbook stream is still open", output.toFile().getCanonicalFile(), descriptor.getCanonicalFile());
        }
        try (Workbook workbook = WorkbookFactory.create(output.toFile())) {
            Sheet tables = workbook.getSheet("tables");
            assertNotNull(tables);
            StringBuilder cells = new StringBuilder();
            for (Row row : tables) for (Cell cell : row) cells.append(cell.toString()).append('\n');
            assertTrue(cells.toString(), cells.toString().contains("AUTHORS"));
            assertTrue(cells.toString(), cells.toString().contains("BOOKS"));
            assertTrue(cells.toString(), cells.toString().contains("[AUTHORS] ID"));
            assertTrue(cells.toString(), cells.toString().contains("Title & note"));
        }
    }

    @Test
    public void docxContainsTableTextAndEmbeddedRelationshipImages() throws Exception {
        try (ZipFile document = new ZipFile(generate("docx", null).toFile())) {
            String xml;
            try (InputStream input = document.getInputStream(document.getEntry("word/document.xml"))) {
                xml = new String(input.readAllBytes(), StandardCharsets.UTF_8);
            }
            assertTrue(xml, xml.contains("AUTHORS"));
            assertTrue(xml, xml.contains("BOOKS"));
            assertTrue(xml, xml.contains("AUTHOR_ID"));
            assertTrue(xml, xml.contains("Title &amp; note"));
            assertTrue(xml, xml.contains("w:name=\"key$PK_AUTHORS\""));
            assertTrue(xml, xml.contains("w:anchor=\"key$PK_AUTHORS\""));
            assertTrue(xml, xml.matches("(?s).*<w:tcW(?=[^>]*w:type=\"pct\")(?=[^>]*w:w=\"750\")[^>]*>.*"));
            assertTrue(document.stream().anyMatch(entry -> entry.getName().startsWith("word/media/")));
        }
    }

    @Test
    public void customHtmlTemplateReceivesActualMetadata() throws Exception {
        Path template = temporary.newFile("custom.html").toPath();
        Files.writeString(template, "<html xmlns:th=\"http://www.thymeleaf.org\"><body><p th:each=\"table : ${tables}\" th:text=\"${table.name}\"></p></body></html>", StandardCharsets.UTF_8);
        String html = Files.readString(generate("html", template), StandardCharsets.UTF_8);
        assertTrue(html, html.contains("<p>AUTHORS</p>"));
        assertTrue(html, html.contains("<p>BOOKS</p>"));
        assertFalse(html, html.contains("th:text"));
    }

    private Path generate(String type, Path template) throws Exception {
        Path directory = temporary.newFolder(type).toPath();
        SchemeReporter.generate(configuration(sharedJdbcUrl, type, directory, template));
        Path output = directory.resolve("PUBLIC." + ("excel".equals(type) ? "xlsx" : type));
        assertTrue("Missing " + output, Files.isRegularFile(output));
        return output;
    }

    private Configuration configuration(String url, String type, Path directory, Path template) {
        return new Configuration().withJdbc(new Jdbc().withDriverClass("org.h2.Driver"))
                .withDatabase(new Database().withUrl(url).withUser("sa").withPassword("")
                        .withInputSchema("PUBLIC").withIncludes("AUTHORS|BOOKS").withExcludes(""))
                .withGenerator(new Generator().withReporterClass(type).withOutputDirectory(directory.toString())
                        .withTemplate(template == null ? "" : template.toString()));
    }
}
