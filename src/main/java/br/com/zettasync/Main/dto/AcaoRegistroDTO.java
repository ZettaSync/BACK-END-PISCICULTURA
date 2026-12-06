package br.com.zettasync.Main.dto;

import br.com.zettasync.Main.enums.TipoAtividade;

public class AcaoRegistroDTO {

    private TipoAtividade tipo;
    private Long usuarioId;

    public AcaoRegistroDTO() {}
    public TipoAtividade getTipo() {return tipo;}
    public void setTipo(TipoAtividade tipo) {this.tipo = tipo;}
    public Long getUsuarioId() {return usuarioId;}
    public void setUsuarioId(Long usuarioId) {this.usuarioId = usuarioId;}
}