module com.mycompany.memoryallocation {
    requires javafx.controls;
    requires javafx.fxml;

    opens com.mycompany.memoryallocation to javafx.fxml;
    opens model to javafx.fxml;

    exports com.mycompany.memoryallocation;
}