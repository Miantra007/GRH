package mg.grh.dto.achat;

import lombok.AllArgsConstructor;
import lombok.Getter;
import mg.grh.model.achat.Article;

import java.math.BigDecimal;

/** Solde de stock d'un article, calculé à partir des mouvements. */
@Getter @AllArgsConstructor
public class EtatArticle {
    private final Article article;
    private final BigDecimal disponible;
    private final BigDecimal quarantaine;
    private final BigDecimal reserve;
    private final BigDecimal libre;
}
