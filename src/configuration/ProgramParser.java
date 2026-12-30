package configuration;

import model.OpenMode;
import model.Operation;
import java.util.ArrayList;
import java.util.List;

public final class ProgramParser{

	private ProgramParser() {}

	public static List<Operation> parseLines(List<String> lines){
		List<Operation> ops = new ArrayList<>();
		for(int i = 0; i < lines.size(); i++){
			String withoutComment = stripComment(lines.get(i));
			String line = withoutComment.trim();
			if(line.isEmpty())
				continue;
			ops.add(parseLine(line, i+1));
		}
		return ops;
	}

	private static String stripComment(String line){
		boolean inQuotes = false;
		for(int i=0; i<line.length(); i++){
			char c = line.charAt(i);
			if(c == '\\' && inQuotes && i + 1 < line.length()){
				i++;
				continue;
			}
			if(c == '"')
				inQuotes = !inQuotes;
			else if(c == '#' && !inQuotes)
				return line.substring(0,i);
		}
		return line;
	}

	private static Operation parseLine(String line, int lineNumber){
		List<String> tokens = tokenize(line, lineNumber);
		if(tokens.isEmpty())
			throw new IllegalArgumentException("Prazna naredba na liniji "+ lineNumber);
		String cmd = tokens.get(0).toUpperCase();
		try{
			switch(cmd){
				case "THINK": {
					requireArguments(tokens, 2, lineNumber, "THINK duration");
					int duration = Integer.parseInt(tokens.get(1));
					if(duration < 0){
						throw new IllegalArgumentException("THINK na liniji "+ lineNumber +" ima negativno trajanje ("+ duration +"), a trajanje ne moze biti manje od nule");
					}
					return Operation.think(duration, lineNumber);
				}
				case "OPEN": {
					requireArguments(tokens, 5, lineNumber, "OPEN path mode as handle");
					if(!tokens.get(3).equalsIgnoreCase("as")){
						throw new IllegalArgumentException("Ocekivano 'as' u OPEN naredbi, linija "+ lineNumber);
					}
					String path = tokens.get(1);
					if(path.trim().isEmpty()){
						throw new IllegalArgumentException("OPEN na liniji "+ lineNumber +" ima praznu putanju");
					}
					OpenMode mode = OpenMode.parse(tokens.get(2));
					String fileHandle = requireHandle(tokens.get(4), lineNumber, cmd);
					return Operation.open(path, mode, fileHandle, lineNumber);
				}
				case "READ":
					requireArguments(tokens, 2, lineNumber, "READ handle");
					return Operation.read(requireHandle(tokens.get(1), lineNumber, cmd), lineNumber);
				case "WRITE":
					requireArguments(tokens, 3, lineNumber, "WRITE handle \"data\"");
					return Operation.write(requireHandle(tokens.get(1), lineNumber, cmd), tokens.get(2), lineNumber);
				case "APPEND":
					requireArguments(tokens, 3, lineNumber, "APPEND handle \"data\"");
					return Operation.append(requireHandle(tokens.get(1), lineNumber, cmd), tokens.get(2), lineNumber);
				case "CLOSE":
					requireArguments(tokens, 2, lineNumber, "CLOSE handle");
					return Operation.close(requireHandle(tokens.get(1), lineNumber, cmd), lineNumber);
				default:
					throw new IllegalArgumentException("Nepoznata operacija '"+cmd+"' na liniji "+ lineNumber);
			}
		}catch(NumberFormatException e){
			throw new IllegalArgumentException("Neispravan broj u naredbi na liniji "+ lineNumber + ": '"+ line+"'");
		}
	}

	private static String requireHandle(String handle, int lineNumber, String command){
		if(handle == null || handle.trim().isEmpty()){
			throw new IllegalArgumentException("Naredba "+ command +" na liniji "+ lineNumber +" ima prazan naziv handle-a");
		}
		return handle;
	}

	private static void requireArguments(List<String> tokens, int expected, int lineNumber, String usage){
		if(tokens.size() != expected){
			throw new IllegalArgumentException("Neispravan broj argumenata na liniji "+ lineNumber+" (ocekivani oblik: "+usage+"), dobijeno: '"+ String.join(" ", tokens)+"'");
		}
	}

	private static List<String> tokenize(String line, int lineNumber){
		List<String> tokens = new ArrayList<>();
		int i = 0;
		int n = line.length();
		while(i < n){
			while(i<n && Character.isWhitespace(line.charAt(i)))
				i++;
			if(i >= n)
				break;
			if(line.charAt(i) == '"'){
				i++;
				StringBuilder sb = new StringBuilder();
				while (i < n && line.charAt(i) != '"'){
					char c = line.charAt(i);
					if(c == '\\' && i + 1 < n){
						char next = line.charAt(i + 1);
						if(next == 'n'){
							sb.append('\n');
							i+=2;
							continue;
						}
						if(next == 't'){
							sb.append('\t');
							i+=2;
							continue;
						}
						if(next == '"' || next == '\\'){
							sb.append(next);
							i+=2;
							continue;
						}
					}
					sb.append(c);
					i++;
				}
				if(i >= n){
					throw new IllegalArgumentException("Nezatvoren navodnik na liniji "+lineNumber +": '"+line+"'");
				}
				i++;
				tokens.add(sb.toString());
			}
			else{
				int start = i;
				while(i<n && !Character.isWhitespace(line.charAt(i)))
					i++;
				tokens.add(line.substring(start, i));
			}
		}
		return tokens;
	}
}