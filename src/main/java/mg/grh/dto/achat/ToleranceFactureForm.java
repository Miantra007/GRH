package mg.grh.dto.achat;
import lombok.Getter; import lombok.Setter;
import java.math.BigDecimal;
/** 7.3 : tolérances de prix et de quantité appliquées au rapprochement. */
@Getter @Setter
public class ToleranceFactureForm {
 private BigDecimal tolerancePrixPct;
 private BigDecimal toleranceQtePct;
}
