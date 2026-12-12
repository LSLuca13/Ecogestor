package br.com.ecogestor.model;

public class Empresa {
    private String nome = "Fossas Ecológicas";
    private String documento = "31.371.742/0001-57";
    private String endereco = "Estrada Arraial D’Ajuda/Trancoso, km 07, Arraial D’Ajuda";
    private String cidade = "Porto Seguro/BA";
    private String cep = "45816-000";
    private String telefone = "(73) 99930550 / (73) 999944502";
    private String email = "alexfossasecologicas@gmail.com";
    private String banco = "C6 Bank";
    private String favorecido = "AFS Guimarães Eireli";
    private String agencia = "";
    private String conta = "";
    private String pix = "";
    private String pagamento = "50% na aprovação e 50% na entrega.";
    private String observacoes = "";

    public Empresa() {}

    public String getNome() {
        return nome;
    }

    public void setNome(String nome) {
        this.nome = nome == null ? "" : nome;
    }

    public String getDocumento() {
        return documento;
    }

    public void setDocumento(String documento) {
        this.documento = documento == null ? "" : documento;
    }

    public String getEndereco() {
        return endereco;
    }

    public void setEndereco(String endereco) {
        this.endereco = endereco == null ? "" : endereco;
    }

    public String getCidade() {
        return cidade;
    }

    public void setCidade(String cidade) {
        this.cidade = cidade == null ? "" : cidade;
    }

    public String getCep() {
        return cep;
    }

    public void setCep(String cep) {
        this.cep = cep == null ? "" : cep;
    }

    public String getTelefone() {
        return telefone;
    }

    public void setTelefone(String telefone) {
        this.telefone = telefone == null ? "" : telefone;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email == null ? "" : email;
    }

    public String getBanco() {
        return banco;
    }

    public void setBanco(String banco) {
        this.banco = banco == null ? "" : banco;
    }

    public String getFavorecido() {
        return favorecido;
    }

    public void setFavorecido(String favorecido) {
        this.favorecido = favorecido == null ? "" : favorecido;
    }

    public String getAgencia() {
        return agencia;
    }

    public void setAgencia(String agencia) {
        this.agencia = agencia == null ? "" : agencia;
    }

    public String getConta() {
        return conta;
    }

    public void setConta(String conta) {
        this.conta = conta == null ? "" : conta;
    }

    public String getPix() {
        return pix;
    }

    public void setPix(String pix) {
        this.pix = pix == null ? "" : pix;
    }

    public String getPagamento() {
        return pagamento;
    }

    public void setPagamento(String pagamento) {
        this.pagamento = pagamento == null ? "" : pagamento;
    }

    public String getObservacoes() {
        return observacoes;
    }

    public void setObservacoes(String observacoes) {
        this.observacoes = observacoes == null ? "" : observacoes;
    }
}
