module com.example.flashcard {
    requires javafx.controls;
    requires javafx.fxml;
    requires org.json;
    requires java.net.http;
    requires com.fasterxml.jackson.databind;
    requires java.desktop;
    requires socket.io.client;
    requires engine.io.client;


    opens com.example.flashcard to javafx.fxml;
    exports com.example.flashcard;

}