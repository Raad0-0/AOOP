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
    opens com.example.flashcard.model to com.fasterxml.jackson.databind;

    exports com.example.flashcard;
    exports com.example.flashcard.service;
    exports com.example.flashcard.model;

}