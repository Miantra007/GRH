package mg.grh.model.achat;
import java.io.Serializable; import java.util.Objects;
public class BcLigneVersionId implements Serializable {
 private Integer version; private Integer ligne;
 public BcLigneVersionId() {}
 public BcLigneVersionId(Integer version,Integer ligne){this.version=version;this.ligne=ligne;}
 @Override public boolean equals(Object o){if(this==o)return true;if(!(o instanceof BcLigneVersionId x))return false;return Objects.equals(version,x.version)&&Objects.equals(ligne,x.ligne);}
 @Override public int hashCode(){return Objects.hash(version,ligne);}
}
