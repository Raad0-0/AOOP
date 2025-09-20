module com.example.flashcard {
    requires javafx.controls;
    requires javafx.fxml;
    requires org.json;


    opens com.example.flashcard to javafx.fxml;
    exports com.example.flashcard;
}