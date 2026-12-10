package mg.grh.repository.achat;
import mg.grh.model.achat.Article;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
public interface ArticleRepository extends JpaRepository<Article, Integer> { List<Article> findByActifTrueAndTypeDemandeIdOrderByDesignationAsc(Integer typeId); }
