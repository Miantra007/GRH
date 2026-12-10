package mg.grh.dto.achat;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.math.BigDecimal;
@Getter @Setter @NoArgsConstructor
public class ParametreConsultationForm { private Integer nbMinFournisseurs; private BigDecimal seuilEcartPrixPct; private Integer seuilEcartDelaiLivraisonJ; private Integer seuilEcartDelaiPaiementJ; }
