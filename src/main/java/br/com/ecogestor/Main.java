package br.com.ecogestor;

import br.com.ecogestor.ui.EcoGestorApp;

import javafx.application.Application;

public final class Main {
    private Main() {}

    // Inicia a interface e permite executar o programa pelo arquivo empacotado.
    public static void main(String[] args) {
        Application.launch(EcoGestorApp.class, args);
    }
}
